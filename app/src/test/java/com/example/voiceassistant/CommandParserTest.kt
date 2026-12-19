package com.example.voiceassistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CommandParserTest {

    @Test
    fun parsesAlarmTimes() {
        assertEquals(7 to 0, AlarmParser.parseAlarmTime("Set an alarm for 7 AM"))
        assertEquals(19 to 30, AlarmParser.parseAlarmTime("set alarm for 7:30 pm"))
        assertEquals(6 to 15, AlarmParser.parseAlarmTime("wake me with an alarm for 6:15"))
        assertEquals(12 to 0, AlarmParser.parseAlarmTime("set alarm for 12 pm"))
        assertEquals(0 to 0, AlarmParser.parseAlarmTime("set alarm for 12 am"))
        assertNull(AlarmParser.parseAlarmTime("set an alarm"))
    }

    @Test
    fun parsesTimerDurations() {
        assertEquals(600, AlarmParser.parseTimerSeconds("Set a timer for 10 minutes"))
        assertEquals(5400, AlarmParser.parseTimerSeconds("Set a timer for 1 hour 30 minutes"))
        assertEquals(45, AlarmParser.parseTimerSeconds("timer for 45 seconds"))
        assertNull(AlarmParser.parseTimerSeconds("set a timer"))
    }

    @Test
    fun describesTimesAndTimers() {
        assertEquals("7:00 AM", AlarmParser.describeTime(7, 0))
        assertEquals("12:00 PM", AlarmParser.describeTime(12, 0))
        assertEquals("6:30 PM", AlarmParser.describeTime(18, 30))
        assertEquals("10 minutes", AlarmParser.describeTimer(600))
        assertEquals("1 hour 30 minutes", AlarmParser.describeTimer(5400))
    }

    @Test
    fun parsesSmsRequests() {
        assertEquals(SmsRequest("John", ""), SmsParser.parse("Send a message to John"))
        assertEquals(
            SmsRequest("John", "I am late"),
            SmsParser.parse("Send a message to John saying I am late")
        )
        assertEquals(
            SmsRequest("Mom", "call me"),
            SmsParser.parse("Text Mom that says call me")
        )
        assertEquals(SmsRequest("1234567890", "hi"), SmsParser.parse("text 1234567890 saying hi"))
        assertNull(SmsParser.parse("send a message to"))
    }

    @Test
    fun parsesConfirmationReplies() {
        assertEquals(ConfirmationReply.YES, ConfirmationReply.parse("yes"))
        assertEquals(ConfirmationReply.YES, ConfirmationReply.parse("Yeah, sure"))
        assertEquals(ConfirmationReply.YES, ConfirmationReply.parse("go ahead"))
        assertEquals(ConfirmationReply.NO, ConfirmationReply.parse("no"))
        assertEquals(ConfirmationReply.NO, ConfirmationReply.parse("No, cancel it"))
        assertEquals(ConfirmationReply.UNKNOWN, ConfirmationReply.parse("maybe later"))
        assertEquals(ConfirmationReply.UNKNOWN, ConfirmationReply.parse(""))
        assertEquals(ConfirmationReply.UNKNOWN, ConfirmationReply.parse(null))
    }
}
