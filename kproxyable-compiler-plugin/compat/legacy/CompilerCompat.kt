@file:OptIn(org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI::class)
package com.elianfabian.kproxyable.prototype.compiler

import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.expressions.IrConst
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.util.DeepCopyIrTreeWithSymbols
import org.jetbrains.kotlin.ir.util.DeepCopySymbolRemapper
import org.jetbrains.kotlin.ir.util.patchDeclarationParents
import org.jetbrains.kotlin.ir.visitors.acceptVoid

/** Source-level differences, compiled against the matching host compiler ABI. */
internal object CompilerCompat {
    // Kotlin 2.0's metadata registrar accepts only literal annotation arguments (KT-58968).
    const val supportsMetadataAnnotationExpressions = false
    fun constantValue(expression: IrExpression?): Any? = (expression as? IrConst<*>)?.value

    fun copyFunction(original: IrSimpleFunction): IrSimpleFunction {
        val remapper = DeepCopySymbolRemapper()
        original.acceptVoid(remapper)
        return (original.transform(DeepCopyIrTreeWithSymbols(remapper, null, null), null) as IrSimpleFunction)
            .patchDeclarationParents(original.parent)
    }

    fun resetInlineIdentity(function: IrSimpleFunction) {
        function.attributeOwnerId = function
        function.originalBeforeInline = null
    }

    fun renumberParameters(function: IrSimpleFunction) {
        function.valueParameters.forEachIndexed { index, parameter -> parameter.index = index }
    }
}
