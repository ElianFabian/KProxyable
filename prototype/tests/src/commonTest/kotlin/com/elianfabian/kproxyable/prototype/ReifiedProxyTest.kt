package com.elianfabian.kproxyable.prototype

import com.elianfabian.kproxyable.KProxy

import com.elianfabian.kproxyable.ProxyHandler
import kotlin.test.*

private inline fun <reified T : Any> first(handler: ProxyHandler, before: () -> Unit): T {
    before()
    return second<T>(handler)
}
private inline fun <reified T : Any> second(handler: ProxyHandler): T = KProxy.create<T>(handler)

class ReifiedProxyTest {
    @Test fun nestedWrappersPreserveTheirCode() {
        val events = mutableListOf<String>()
        val service = first<LocalService>(run { events += "handler"; EchoHandler() }) { events += "before" }
        assertEquals("nested", service.echo("nested"))
        assertEquals(listOf("handler", "before"), events)
    }
    @Test fun genericReification() {
        val service = second<Repository<String>>(EchoHandler())
        assertEquals("generic", service.echo("generic"))
    }
}
