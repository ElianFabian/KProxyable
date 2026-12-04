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
    const val supportsMetadataAnnotationExpressions = true
    fun constantValue(expression: IrExpression?): Any? = (expression as? IrConst)?.value

    fun copyFunction(original: IrSimpleFunction): IrSimpleFunction {
        val remapper = DeepCopySymbolRemapper()
        original.acceptVoid(remapper)
        return (original.transform(DeepCopyIrTreeWithSymbols(remapper), null) as IrSimpleFunction)
            .patchDeclarationParents(original.parent)
    }

    fun resetInlineIdentity(function: IrSimpleFunction) {
        function.attributeOwnerId = function
        // originalBeforeInline was removed in Kotlin 2.1.
    }

    fun renumberParameters(function: IrSimpleFunction) {
        // Kotlin 2.1+ updates indices when the function parameter list changes.
    }
}
