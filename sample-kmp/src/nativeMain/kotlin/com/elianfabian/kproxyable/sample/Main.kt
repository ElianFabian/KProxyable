package com.elianfabian.kproxyable.sample

import com.elianfabian.kproxyable.KProxy
import kotlinx.coroutines.runBlocking

fun main() = runBlocking {
	runCommonTests("KMP (Native)")

	println("\n--- Testing Local Service (Current Module) ---")
	val localService = KProxy.create<NativePlatformService>(DemoHandler())
	val localResult = localService.nativeOnly("Native Input")
	println("Local Result: $localResult")
}
