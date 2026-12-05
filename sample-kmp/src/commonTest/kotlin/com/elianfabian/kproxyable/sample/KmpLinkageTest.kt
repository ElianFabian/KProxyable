package com.elianfabian.kproxyable.sample

import com.elianfabian.kproxyable.proxy
import kotlin.test.Test
import kotlin.test.assertEquals

class KmpLinkageTest {
	@Test
	fun testCommonServiceLinkage() {
		val service = proxy<CommonService>(DemoHandler())
		val result = service.version
		assertEquals("1.0.0-DEMO", result)
	}

	@Test
	fun testLocalServiceLinkage() {
		val service = proxy<KmpLocalService>(DemoHandler())
		val result = service.kmpSpecificAction("Test")
		assertEquals("Processed: Test", result)
	}
}
