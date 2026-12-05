package com.elianfabian.kproxyable.sample

import com.elianfabian.kproxyable.KProxy

suspend fun main() {
	runCommonTests("KMP (JVM)")

	println("\n--- Testing Local Service (Current Module) ---")
	val localService = KProxy.create<KmpLocalService>(DemoHandler())
	val localResult = localService.kmpSpecificAction("KMP Input")
	println("Local Result: $localResult")
}
