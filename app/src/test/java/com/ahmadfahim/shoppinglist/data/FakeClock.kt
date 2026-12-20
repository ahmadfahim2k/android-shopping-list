package com.ahmadfahim.shoppinglist.data

import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * A clock that only moves when the test says so, so timestamps (and therefore sort
 * order) are exact and the tests never depend on how fast the computer is.
 */
class FakeClock(var nowMillis: Long = 1_000L) : Clock() {
    override fun getZone(): ZoneId = ZoneOffset.UTC
    override fun withZone(zone: ZoneId?): Clock = this
    override fun instant(): Instant = Instant.ofEpochMilli(nowMillis)

    fun advance(millis: Long = 1L) {
        nowMillis += millis
    }
}
