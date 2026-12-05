package com.elianfabian.kproxyable.sample

import com.elianfabian.kproxyable.KProxy

suspend fun main() {
	runCommonTests("JS")

	println("\n--- Testing Local Service (Current Module) ---")
	val localService = KProxy.create<JsLocalService>(DemoHandler())
	val localResult = localService.greet("Hello, JS")
	println("Local Result: $localResult")
}
