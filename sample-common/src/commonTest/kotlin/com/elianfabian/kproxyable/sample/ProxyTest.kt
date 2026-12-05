package com.elianfabian.kproxyable.sample

import com.elianfabian.kproxyable.KProxyable
import com.elianfabian.kproxyable.proxy
import kotlin.test.Test
import kotlin.test.assertEquals

@KProxyable
interface MyTestService {
	fun greet(value: String): String
}
class ProxyTest {
	@Test
	fun testProxyGeneration() {
		val service = proxy<MyTestService>(DemoHandler())
		val result = service.greet("World")
		assertEquals("Hello from DemoHandler, World", result)
	}
}
