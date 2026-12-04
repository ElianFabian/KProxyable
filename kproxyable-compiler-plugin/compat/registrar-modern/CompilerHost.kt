@file:OptIn(org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi::class)
package com.elianfabian.kproxyable.prototype.compiler

import org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.cli.common.messages.MessageCollector
import org.jetbrains.kotlin.config.CommonConfigurationKeys

abstract class ProxyRegistrarBase : CompilerPluginRegistrar() {
    override val pluginId: String = "com.elianfabian.kproxyable.prototype"
}
internal fun CompilerConfiguration.proxyMessageCollector(): MessageCollector =
    get(CommonConfigurationKeys.MESSAGE_COLLECTOR_KEY, MessageCollector.NONE)
