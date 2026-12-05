package com.elianfabian.kproxyable.prototype

import com.elianfabian.kproxyable.KProxy

import com.elianfabian.kproxyable.ProxyHandler
import kotlin.coroutines.*
import kotlin.test.*

internal inline fun <reified T : Any> defaultWrapper(handler: ProxyHandler, before: () -> Unit = {}): T {
    before()
    return KProxy.create<T>(handler)
}
private inline fun <reified T : Any> guarded(handler: ProxyHandler, after: () -> Unit): T =
    try { KProxy.create<T>(handler) } finally { after() }
private inline fun <reified T : Any> callbackWrapper(handler: ProxyHandler, noinline before: () -> Unit): T {
    val saved = before
    saved()
    return KProxy.create<T>(handler)
}
private inline fun <reified T : Any> receiverWrapper(handler: ProxyHandler, before: () -> Unit): T {
    before()
    return KProxy.create<T>(handler)
}
private fun returnFromLambda(): String {
    receiverWrapper<LocalService>(EchoHandler()) { return "returned" }
    error("unreachable")
}
private suspend inline fun <reified T : Any> suspendWrapper(handler: ProxyHandler): T = KProxy.create<T>(handler)

private class MemberWrapper(val events: MutableList<String>) {
    inline fun <reified T : Any> create(handler: ProxyHandler): T {
        events += "member"
        return KProxy.create<T>(handler)
    }
}
private suspend inline fun <reified T : Any> pausingWrapper(handler: ProxyHandler, crossinline pause: suspend () -> Unit): T {
    pause()
    return KProxy.create<T>(handler)
}

class InlineSemanticsTest {
    @Test fun noinlineFunctionReference() {
        val events = mutableListOf("before")
        val service = callbackWrapper<LocalService>(EchoHandler(), events::clear)
        assertTrue(events.isEmpty())
        assertEquals("noinline reference", service.echo("noinline reference"))
    }

    @Test fun memberReceiverEvaluatedOnce() {
        var calls = 0
        val events = mutableListOf<String>()
        val service = run { calls++; MemberWrapper(events) }.create<LocalService>(EchoHandler())
        assertEquals(1, calls)
        assertEquals(listOf("member"), events)
        assertEquals("member", service.echo("member"))
    }
    @Test fun wrapperActuallySuspendsAndResumes() {
        var result: Result<LocalService>? = null
        var paused: Continuation<Unit>? = null
        val operation: suspend () -> LocalService = {
            pausingWrapper<LocalService>(EchoHandler()) { suspendCoroutine<Unit> { paused = it } }
        }
        operation.startCoroutine(object : Continuation<LocalService> {
            override val context = EmptyCoroutineContext
            override fun resumeWith(value: Result<LocalService>) { result = value }
        })
        assertNull(result)
        assertNotNull(paused).resume(Unit)
        assertEquals("resumed", result!!.getOrThrow().echo("resumed"))
    }

    @Test fun defaultLambda() {
        assertEquals("default", defaultWrapper<LocalService>(EchoHandler()).echo("default"))
    }
    @Test fun finallyExecutesOnce() {
        var calls = 0
        val service = guarded<LocalService>(EchoHandler()) { calls++ }
        assertEquals(1, calls)
        assertEquals("finally", service.echo("finally"))
    }
    @Test fun noinlineCallbackKeepsCapture() {
        val events = mutableListOf<String>()
        val service = callbackWrapper<LocalService>(EchoHandler()) { events += "callback" }
        assertEquals(listOf("callback"), events)
        assertEquals("noinline", service.echo("noinline"))
    }
    @Test fun nonLocalReturnSkipsConstruction() {
        assertEquals("returned", returnFromLambda())
    }
    @Test fun suspendInlineWrapper() {
        var result: Result<LocalService>? = null
        val operation: suspend () -> LocalService = { suspendWrapper<LocalService>(EchoHandler()) }
        operation.startCoroutine(object : Continuation<LocalService> {
            override val context = EmptyCoroutineContext
            override fun resumeWith(value: Result<LocalService>) { result = value }
        })
        assertEquals("suspend", result!!.getOrThrow().echo("suspend"))
    }
}
