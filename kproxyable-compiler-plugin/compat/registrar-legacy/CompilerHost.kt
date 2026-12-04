@file:OptIn(org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi::class)
package com.elianfabian.kproxyable.prototype.compiler

import org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.cli.common.messages.MessageCollector
import org.jetbrains.kotlin.cli.common.CLIConfigurationKeys

abstract class ProxyRegistrarBase : CompilerPluginRegistrar()
internal fun CompilerConfiguration.proxyMessageCollector(): MessageCollector =
    get(CLIConfigurationKeys.MESSAGE_COLLECTOR_KEY, MessageCollector.NONE)
