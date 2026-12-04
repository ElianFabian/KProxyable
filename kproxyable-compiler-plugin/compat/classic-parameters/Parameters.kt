@file:OptIn(org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI::class)
package com.elianfabian.kproxyable.prototype.compiler

import org.jetbrains.kotlin.ir.declarations.*
import org.jetbrains.kotlin.ir.expressions.*
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.visitors.*

// Preserve the logical parameter layout of protocol v1 on Kotlin 2.0/2.1.
internal abstract class ProxyVisitorVoid : IrElementVisitorVoid
internal var IrFunction.proxyValueParameters: List<IrValueParameter>
    get() = valueParameters
    set(value) { valueParameters = value }
internal var IrFunction.proxyExtensionReceiverParameter: IrValueParameter?
    get() = extensionReceiverParameter
    set(value) { extensionReceiverParameter = value }
internal val IrFunction.proxyDispatchReceiverParameter: IrValueParameter? get() = dispatchReceiverParameter
internal val IrFunction.proxyContextReceiverCount: Int get() = contextReceiverParametersCount
internal val IrFunctionAccessExpression.proxyValueArgumentsCount: Int get() = valueArgumentsCount
internal var IrFunctionAccessExpression.proxyDispatchReceiver: IrExpression?
    get() = dispatchReceiver
    set(value) { dispatchReceiver = value }
internal val IrFunctionAccessExpression.proxyExtensionReceiver: IrExpression? get() = extensionReceiver
internal fun IrFunctionAccessExpression.proxyGetValueArgument(index: Int): IrExpression? = getValueArgument(index)
internal fun IrFunctionAccessExpression.proxyPutValueArgument(index: Int, value: IrExpression?) { putValueArgument(index, value) }
internal val IrMemberAccessExpression<*>.proxyTypeArgumentsCount: Int get() = typeArgumentsCount
internal fun IrMemberAccessExpression<*>.proxyGetTypeArgument(index: Int): IrType? = getTypeArgument(index)
internal fun IrMemberAccessExpression<*>.proxyPutTypeArgument(index: Int, value: IrType?) { putTypeArgument(index, value) }
