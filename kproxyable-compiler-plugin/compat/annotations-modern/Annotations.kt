@file:OptIn(org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI::class)
package com.elianfabian.kproxyable.prototype.compiler

import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.expressions.IrAnnotation
import org.jetbrains.kotlin.ir.expressions.impl.*
import org.jetbrains.kotlin.ir.symbols.IrClassSymbol
import org.jetbrains.kotlin.ir.util.constructors
import org.jetbrains.kotlin.ir.util.defaultType
import org.jetbrains.kotlin.ir.util.parentAsClass

internal typealias ProxyAnnotation = IrAnnotation
internal fun proxyAnnotation(function: IrSimpleFunction, annotation: IrClassSymbol): ProxyAnnotation =
    IrAnnotationImpl.fromSymbolOwner(function.startOffset, function.endOffset, annotation.owner.defaultType, annotation.owner.constructors.single().symbol)

internal fun ProxyAnnotation.proxyAnnotationClass(): IrClassSymbol = classSymbol
