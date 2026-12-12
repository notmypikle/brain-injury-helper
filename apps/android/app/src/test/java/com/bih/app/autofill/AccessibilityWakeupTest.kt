package com.bih.app.autofill

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.res.XmlResourceParser
import android.view.accessibility.AccessibilityEvent
import androidx.test.core.app.ApplicationProvider
import com.bih.app.R
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser

/** Content-change events used to wake B.I.H. on every scroll. The button,
 *  Read Lens, and screen fill still have the flags they need. Autofill is a
 *  separate service and does not use this file. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AccessibilityWakeupTest {

    @Test
    fun serviceDoesNotSubscribeToEveryContentChange() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val parser = context.resources.getXml(R.xml.accessibility_service_config)
        try {
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT &&
                !(event == XmlPullParser.START_TAG && parser.name == "accessibility-service")
            ) {
                event = parser.next()
            }
            assertTrue("root tag was ${parser.name}", parser.name == "accessibility-service")

            val events = attr(parser, "accessibilityEventTypes")
            val flags = attr(parser, "accessibilityFlags")
            val timeout = attr(parser, "notificationTimeout")
            val canRead = attr(parser, "canRetrieveWindowContent")
            val described = "events=$events flags=$flags timeout=$timeout canRead=$canRead"

            val eventBits = bits(events)
            val contentChanged = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
            val stateChanged = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
            val noContentSpam = if (eventBits != null) {
                eventBits and contentChanged == 0 && eventBits and stateChanged != 0
            } else {
                !events.contains("typeWindowContentChanged") &&
                    events.contains("typeWindowStateChanged")
            }
            assertTrue(described, noContentSpam)

            val timeoutMs = timeout.removeSuffix("ms").toLongOrNull()
            assertTrue(described, timeoutMs != null && timeoutMs >= 10_000L)

            val flagBits = bits(flags)
            val hasButton = if (flagBits != null) {
                val button = AccessibilityServiceInfo.FLAG_REQUEST_ACCESSIBILITY_BUTTON
                val windows = AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
                flagBits and button != 0 && flagBits and windows != 0
            } else {
                flags.contains("flagRequestAccessibilityButton") &&
                    flags.contains("flagRetrieveInteractiveWindows")
            }
            assertTrue(described, hasButton)
            assertTrue(described, canRead == "true" || canRead == "1")
        } finally {
            parser.close()
        }
    }

    /** Compiled resources store flags as hex, like 0x20. */
    private fun bits(raw: String): Int? = when {
        raw.startsWith("0x") || raw.startsWith("0X") -> raw.drop(2).toIntOrNull(16)
        else -> raw.toIntOrNull()
    }

    private fun attr(parser: XmlResourceParser, name: String): String {
        val ns = "http://schemas.android.com/apk/res/android"
        parser.getAttributeValue(ns, name)?.let { return it }
        for (i in 0 until parser.attributeCount) {
            val n = parser.getAttributeName(i).orEmpty()
            if (n == name || n.endsWith(":$name") || n.endsWith(name)) {
                return parser.getAttributeValue(i).orEmpty()
            }
        }
        return ""
    }
}
