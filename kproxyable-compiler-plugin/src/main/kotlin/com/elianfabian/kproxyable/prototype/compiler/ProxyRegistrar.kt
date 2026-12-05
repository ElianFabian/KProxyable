@file:OptIn(org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi::class, org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI::class)
package com.elianfabian.kproxyable.prototype.compiler

import org.jetbrains.kotlin.backend.common.extensions.*
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSeverity
import org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.ir.declarations.*
import org.jetbrains.kotlin.ir.expressions.*
import org.jetbrains.kotlin.ir.expressions.impl.*
import org.jetbrains.kotlin.ir.types.*
import org.jetbrains.kotlin.ir.util.*
import org.jetbrains.kotlin.backend.common.IrElementTransformerVoidWithContext
import org.jetbrains.kotlin.ir.visitors.transformChildrenVoid
import org.jetbrains.kotlin.name.*

internal val PROXY_API_PACKAGES = listOf("com.elianfabian.kproxyable", "com.elianfabian.kproxyable.prototype")
internal fun IrSimpleFunction.isProxyEntryPoint(): Boolean =
    fqNameWhenAvailable?.asString() == "com.elianfabian.kproxyable.KProxy.create"

// KProxy is stateless, so its literal singleton receiver needs no runtime access.
// Expressions returning that singleton can have effects and must run before the handler.
internal fun preserveProxyReceiver(call: IrCall, replacement: IrExpression): IrExpression {
    val receiver = call.proxyDispatchReceiver ?: return replacement
    if (receiver is IrGetObjectValue) return replacement
    return IrBlockImpl(call.startOffset, call.endOffset, replacement.type, null, listOf(receiver, replacement))
}

class ProxyRegistrar : ProxyRegistrarBase() {
    override val supportsK2: Boolean = true
    override fun CompilerPluginRegistrar.ExtensionStorage.registerExtensions(configuration: CompilerConfiguration) {
        IrGenerationExtension.registerExtension(ProxyExtension(configuration))
    }
}

internal class ProxyResolutionException(message: String) : IllegalArgumentException(message)

internal fun proxyClass(context: IrPluginContext, type: IrType, fromFile: IrFile): IrClass {
    val source = type.classOrNull?.owner ?: throw ProxyResolutionException("Expected a concrete proxy interface")
    if (source.kind != org.jetbrains.kotlin.descriptors.ClassKind.INTERFACE) throw ProxyResolutionException("Proxy target must be an interface: ${source.fqNameWhenAvailable}")
    val id = requireNotNull(source.classId)
    val proxyId = ClassId(id.packageFqName, Name.identifier("_${source.name.asString()}Proxy"))
    return context.proxyFindClass(proxyId, fromFile)?.owner ?: throw ProxyResolutionException("Missing generated proxy $proxyId; annotate the interface with @KProxyable and run KSP")
}

private class ProxyExtension(val configuration: CompilerConfiguration) : IrGenerationExtension {
    override fun generate(moduleFragment: IrModuleFragment, pluginContext: IrPluginContext) {
        try {
            generateFactoryBridges(moduleFragment, pluginContext, configuration)
        } catch (error: ProxyResolutionException) {
            configuration.proxyMessageCollector().report(CompilerMessageSeverity.ERROR, error.message!!)
            return
        }
        moduleFragment.transformChildrenVoid(object : IrElementTransformerVoidWithContext() {
            override fun visitCall(expression: IrCall): IrExpression {
                val call = super.visitCall(expression) as IrCall
                if (!call.symbol.owner.isProxyEntryPoint()) return call
                val type = requireNotNull(call.proxyGetTypeArgument(0))
                val argument = requireNotNull(call.proxyGetValueArgument(0))
                if (type.classOrNull == null) return call
                val target = try { proxyClass(pluginContext, type, currentFile) } catch (error: ProxyResolutionException) {
                    configuration.proxyMessageCollector().report(CompilerMessageSeverity.ERROR, error.message!!)
                    return call
                }
                val args = (type as IrSimpleType).arguments.map { it.typeOrNull ?: pluginContext.irBuiltIns.nothingType }
                val construction = IrConstructorCallImpl.fromSymbolOwner(
                    call.startOffset, call.endOffset, target.symbol.typeWith(args), target.constructors.single().symbol,
                ).apply {
                    args.forEachIndexed { index, arg -> proxyPutTypeArgument(index, arg) }
                    proxyPutValueArgument(0, argument)
                }
                return preserveProxyReceiver(call, construction)
            }
        })
    }
}
