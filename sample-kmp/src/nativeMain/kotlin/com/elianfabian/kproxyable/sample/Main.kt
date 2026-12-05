package com.elianfabian.kproxyable.sample

import com.elianfabian.kproxyable.proxy
import kotlinx.coroutines.runBlocking

fun main() = runBlocking {
	runCommonTests("KMP (Native)")

	println("\n--- Testing Local Service (Current Module) ---")
	val localService = proxy<NativePlatformService>(DemoHandler())
	val localResult = localService.nativeOnly("Native Input")
	println("Local Result: $localResult")
}
