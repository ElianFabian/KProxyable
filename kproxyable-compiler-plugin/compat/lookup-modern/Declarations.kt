package com.elianfabian.kproxyable.prototype.compiler

import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.ir.declarations.IrFile
import org.jetbrains.kotlin.ir.symbols.IrClassSymbol
import org.jetbrains.kotlin.ir.symbols.IrSimpleFunctionSymbol
import org.jetbrains.kotlin.name.CallableId
import org.jetbrains.kotlin.name.ClassId

internal fun IrPluginContext.proxyFindClass(id: ClassId, fromFile: IrFile): IrClassSymbol? =
    finderForSource(fromFile).findClass(id)
internal fun IrPluginContext.proxyFindFunctions(id: CallableId, fromFile: IrFile): Collection<IrSimpleFunctionSymbol> =
    finderForSource(fromFile).findFunctions(id)
