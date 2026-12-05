package com.elianfabian.kproxyable.sample

import com.elianfabian.kproxyable.proxy

suspend fun main() {
	runCommonTests("KMP (JVM)")

	println("\n--- Testing Local Service (Current Module) ---")
	val localService = proxy<KmpLocalService>(DemoHandler())
	val localResult = localService.kmpSpecificAction("KMP Input")
	println("Local Result: $localResult")
}
