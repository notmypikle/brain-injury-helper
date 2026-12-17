package com.bih.app.autofill

import org.junit.Assert.assertEquals
import org.junit.Test

class AnswerFillTest {

    @Test
    fun passwordAndPaymentBoxesAreNeverFilled() {
        assertEquals(
            AnswerFill.Kind.PASSWORD,
            AnswerFill.kind(hasField = true, editable = true, password = true),
        )
        assertEquals(
            AnswerFill.Kind.PASSWORD,
            AnswerFill.kind(
                hasField = true,
                editable = true,
                password = false,
                hint = "Card number",
            ),
        )
        assertEquals(
            AnswerFill.Kind.PASSWORD,
            AnswerFill.kind(
                hasField = true,
                editable = true,
                password = false,
                viewId = "com.shop:id/credit_card",
            ),
        )
        assertEquals(
            listOf(AnswerFill.Step.REFUSE),
            AnswerFill.steps(AnswerFill.Kind.PASSWORD, canSetText = true, canPaste = true),
        )
    }

    @Test
    fun noFocusedBoxCopiesInsteadOfTyping() {
        assertEquals(
            AnswerFill.Kind.NONE,
            AnswerFill.kind(hasField = false, editable = false, password = false),
        )
        assertEquals(
            listOf(AnswerFill.Step.COPY),
            AnswerFill.steps(AnswerFill.Kind.NONE, canSetText = false, canPaste = false),
        )
    }

    @Test
    fun anEditableBoxTriesSetTextThenPasteThenCopy() {
        assertEquals(
            listOf(AnswerFill.Step.SET_TEXT, AnswerFill.Step.PASTE, AnswerFill.Step.COPY),
            AnswerFill.steps(AnswerFill.Kind.EDITABLE, canSetText = true, canPaste = true),
        )
        assertEquals(
            listOf(AnswerFill.Step.PASTE, AnswerFill.Step.COPY),
            AnswerFill.steps(AnswerFill.Kind.EDITABLE, canSetText = false, canPaste = true),
        )
        assertEquals(
            listOf(AnswerFill.Step.COPY),
            AnswerFill.steps(AnswerFill.Kind.EDITABLE, canSetText = false, canPaste = false),
        )
    }
}
