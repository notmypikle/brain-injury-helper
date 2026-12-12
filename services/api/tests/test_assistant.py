"""Tests for the real assistant (user feedback 2026-11-10: stop the echo)."""

import pytest
from fastapi.testclient import TestClient


@pytest.fixture()
def client(tmp_path, monkeypatch):
    monkeypatch.setenv("BIH_DB_PATH", str(tmp_path / "test.db"))
    from app.main import app

    return TestClient(app)


def chat(client, message):
    r = client.post("/chat", json={"message": message})
    assert r.status_code == 200
    body = r.json()
    assert body["safety_flag"] is False
    return body["reply"]


def test_reminder_without_time_asks_when(client):
    reply = chat(client, "remind me to call the doctor")
    assert "When should I remind you" in reply
    # Nothing saved yet — confirm-before-save principle.
    assert client.get("/reminders").json() == []


def test_reminder_with_time_is_saved(client):
    reply = chat(client, "remind me to take meds at 6 pm")
    assert "Done" in reply
    reminders = client.get("/reminders").json()
    assert len(reminders) == 1
    assert reminders[0]["text"] == "take meds"
    assert reminders[0]["due_at"].endswith("T18:00:00")


def test_reminder_relative_time(client):
    reply = chat(client, "remind me to stretch in 30 minutes")
    assert "Done" in reply
    assert client.get("/reminders").json()[0]["text"] == "stretch"


def test_remember_to_also_sets_reminder(client):
    chat(client, "remember to drink water in 1 hour")
    assert client.get("/reminders").json()[0]["text"] == "drink water"


def test_whats_on_lists_reminders(client):
    chat(client, "remind me to call mum at 6 pm")
    reply = chat(client, "what's on today?")
    assert "call mum" in reply


def test_when_is_looks_up_reminder(client):
    chat(client, "remind me about the dentist at 9 am")
    reply = chat(client, "when is my dentist?")
    assert "9:00 am" in reply


def test_remember_that_saves_note(client):
    reply = chat(client, "remember that my red folder has my forms")
    assert "Saved" in reply
    assert client.get("/notes").json()[0]["text"] == "my red folder has my forms"


def test_read_my_notes(client):
    chat(client, "remember that parking is level 2")
    reply = chat(client, "read my notes")
    assert "parking is level 2" in reply


def test_routine_walkthrough(client):
    client.post("/routines", json={"name": "morning", "steps": ["Wake up", "Take meds"]})
    reply = chat(client, "morning routine")
    assert "1. Wake up" in reply and "2. Take meds" in reply


def test_stretching_tips_are_not_a_script(client):
    reply = chat(client, "can you give me some stretching tips?")
    assert "Gentle stretching" not in reply
    assert "Neck:" not in reply
    assert "Download my brain" in reply


def test_stretching_routine_is_the_saved_routine_only(client):
    reply = chat(client, "stretching routine")
    assert "Gentle stretching" not in reply
    assert "No routines yet" in reply


def test_own_stretching_routine_walks_through_without_a_script(client):
    client.post("/routines", json={"name": "stretching", "steps": ["Neck rolls", "Arm circles"]})
    reply = chat(client, "stretching routine")
    assert "1. Neck rolls" in reply
    assert "Gentle stretching" not in reply


def test_remind_me_to_stretch_still_asks_when(client):
    # The stretching intent must not swallow reminder requests.
    reply = chat(client, "remind me to stretch")
    assert "When should I remind you" in reply
    assert client.get("/reminders").json() == []


def test_leg_cramp_tips_are_not_the_reminder_list(client):
    reply = chat(client, "can you give me a few tips on what to do for a leg cramp")
    assert "Nothing due" not in reply
    assert "Download my brain" in reply


def test_laundry_tips_are_not_the_reminder_list(client):
    reply = chat(client, "I need to do laundry, any tips?")
    assert "Nothing due" not in reply


def test_fallback_helps_without_echoing(client):
    reply = chat(client, "flibberty gibbet")
    assert "Download my brain" in reply
    assert "You said" not in reply  # never a parrot again


def test_crisis_still_wins_over_assistant(client):
    # Crisis detection runs first and always wins.
    r = client.post("/chat", json={"message": "help me, I want to die"})
    assert r.json()["safety_flag"] is True
    assert "988" in r.json()["reply"]


def test_voice_uses_assistant(client):
    r = client.post("/voice", json={"transcript": "what time is my appointment"})
    assert r.status_code == 200
    assert "appointment" in r.json()["reply_text"]


def test_spelled_out_minutes_set_a_reminder(client):
    reply = chat(client, "remind me to drink water in five minutes")
    assert "Done" in reply
    assert "When should I remind you" not in reply
    assert client.get("/reminders").json()[0]["text"] == "drink water"


def test_please_is_not_the_title_and_cancel_is_real(client):
    reply = chat(client, "set a 6 minute reminder please")
    assert "please" not in reply.lower()
    assert "6-minute reminder set" in reply
    saved = client.get("/reminders").json()
    assert saved[-1]["text"] == "6 minute reminder"
    gone = chat(client, "cancel that reminder")
    assert "Canceled" in gone
    assert "6 minute reminder" in gone
    assert all(item["text"] != "6 minute reminder" for item in client.get("/reminders").json())
    chat(client, "set a 6 minute reminder please")
    both = chat(client, "cancel that reminder and set a reminder to drink water im 5 minutes")
    assert "Canceled" in both
    assert "drink water" in both
    assert "please" not in both.lower()
    texts = [item["text"] for item in client.get("/reminders").json()]
    assert "drink water" in texts
    assert "6 minute reminder" not in texts


def test_everyday_reminder_phrases_stay_local(client):
    phrases = [
        "set a 6 minute reminder to drink water",
        "set a five minute reminder for laundry",
        "set a reminder for 6 minutes to drink water",
        "set a reminder to drink water in 6 minutes",
        "add a 6 minute reminder to drink water",
        "make a reminder to drink water in 6 minutes",
        "schedule a reminder for 6 minutes to drink water",
        "6 minute reminder to drink water",
        "remind me in 6 minutes to drink water",
        "set an alarm for 6 minutes",
        "set a 6 minute alarm",
        "6 minute timer",
        "timer 6 minutes",
        "wake me up in 6 minutes",
        "ping me in 6 minutes",
        "alert me in 6 minutes",
    ]
    for phrase in phrases:
        reply = chat(client, phrase)
        assert "Clock app" not in reply
        assert "When should I remind you" not in reply
        assert "Timer set" in reply or "Done" in reply
    asked = chat(client, "create a reminder to drink water")
    assert "When should I remind you" in asked
    assert "Clock app" not in asked


def test_timer_phrases_set_that_duration(client):
    reply = chat(client, "set a timer for 5 minutes")
    assert "Timer set for 5 minutes" in reply
    reply = chat(client, "five minute timer")
    assert "Timer set for 5 minutes" in reply
    reply = chat(client, "start a 90 second timer")
    assert "Timer set for 90 seconds" in reply
    reply = chat(client, "timer for 20 min")
    assert "Timer set for 20 minutes" in reply


def test_remind_me_about_my_routine_reads_it_back(client):
    reply = chat(client, "can you remind me about my routine?")
    assert "When should I remind you" not in reply
    assert "No routines yet" in reply
    client.post("/routines", json={"name": "morning", "steps": ["Wake up"]})
    reply = chat(client, "what is my routine")
    assert "Wake up" in reply
    assert "When should I remind you" not in reply


def test_dentist_reminder_still_saves(client):
    reply = chat(client, "remind me about the dentist at 9 am")
    assert "Done" in reply
    assert "dentist" in reply


def test_times_use_12_hour_clock(client):
    # User feedback 2026-11-11: 24-hour "military" time is hard to read.
    reply = chat(client, "remind me to take meds at 6 pm")
    assert "6:00 pm" in reply
    assert "18:00" not in reply
