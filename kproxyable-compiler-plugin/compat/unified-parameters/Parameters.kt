@file:OptIn(org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI::class)
package com.elianfabian.kproxyable.prototype.compiler

import org.jetbrains.kotlin.ir.declarations.*
import org.jetbrains.kotlin.ir.expressions.*
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.visitors.*

// Kotlin 2.2 unified receivers and arguments. Protocol v1 still counts context +
// regular parameters separately from dispatch/extension receivers, as in 2.0/2.1.
internal abstract class ProxyVisitorVoid : IrVisitorVoid()
internal var IrFunction.proxyValueParameters: List<IrValueParameter>
    get() = parameters.filter { it.kind == IrParameterKind.Context || it.kind == IrParameterKind.Regular }
    set(value) {
        val receivers = parameters.filter { it.kind == IrParameterKind.DispatchReceiver || it.kind == IrParameterKind.ExtensionReceiver }
        value.forEach { if (it.kind != IrParameterKind.Context) it.kind = IrParameterKind.Regular }
        parameters = receivers + value
    }
internal var IrFunction.proxyExtensionReceiverParameter: IrValueParameter?
    get() = parameters.singleOrNull { it.kind == IrParameterKind.ExtensionReceiver }
    set(value) {
        val remaining = parameters.filter { it.kind != IrParameterKind.ExtensionReceiver }
        if (value == null) parameters = remaining
        else {
            value.kind = IrParameterKind.ExtensionReceiver
            val dispatch = remaining.filter { it.kind == IrParameterKind.DispatchReceiver }
            parameters = dispatch + value + remaining.filter { it.kind != IrParameterKind.DispatchReceiver }
        }
    }
internal val IrFunction.proxyDispatchReceiverParameter: IrValueParameter?
    get() = parameters.singleOrNull { it.kind == IrParameterKind.DispatchReceiver }
internal val IrFunction.proxyContextReceiverCount: Int get() = parameters.count { it.kind == IrParameterKind.Context }
internal val IrFunctionAccessExpression.proxyValueArgumentsCount: Int get() = symbol.owner.proxyValueParameters.size
private fun IrFunctionAccessExpression.receiverIndex(kind: IrParameterKind): Int = symbol.owner.parameters.indexOfFirst { it.kind == kind }
internal var IrFunctionAccessExpression.proxyDispatchReceiver: IrExpression?
    get() = receiverIndex(IrParameterKind.DispatchReceiver).let { if (it < 0) null else arguments[it] }
    set(value) {
        val index = receiverIndex(IrParameterKind.DispatchReceiver)
        if (index >= 0) arguments[index] = value
        else check(value == null) { "No dispatch receiver in target function" }
    }
internal val IrFunctionAccessExpression.proxyExtensionReceiver: IrExpression?
    get() = receiverIndex(IrParameterKind.ExtensionReceiver).let { if (it < 0) null else arguments[it] }
internal fun IrFunctionAccessExpression.proxyGetValueArgument(index: Int): IrExpression? =
    arguments[symbol.owner.proxyValueParameters[index].indexInParameters]
internal fun IrFunctionAccessExpression.proxyPutValueArgument(index: Int, value: IrExpression?) {
    arguments[symbol.owner.proxyValueParameters[index].indexInParameters] = value
}
internal val IrMemberAccessExpression<*>.proxyTypeArgumentsCount: Int get() = typeArguments.size
internal fun IrMemberAccessExpression<*>.proxyGetTypeArgument(index: Int): IrType? = typeArguments[index]
internal fun IrMemberAccessExpression<*>.proxyPutTypeArgument(index: Int, value: IrType?) { typeArguments[index] = value }
