@file:OptIn(org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI::class)
package com.elianfabian.kproxyable.prototype.compiler

import org.jetbrains.kotlin.backend.common.IrElementTransformerVoidWithContext
import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.backend.common.lower.DeclarationIrBuilder
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSeverity
import org.jetbrains.kotlin.descriptors.DescriptorVisibilities
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.builders.*
import org.jetbrains.kotlin.ir.builders.declarations.*
import org.jetbrains.kotlin.ir.declarations.*
import org.jetbrains.kotlin.ir.expressions.*
import org.jetbrains.kotlin.ir.expressions.impl.*
import org.jetbrains.kotlin.ir.symbols.*
import org.jetbrains.kotlin.ir.types.*
import org.jetbrains.kotlin.ir.util.*
import org.jetbrains.kotlin.ir.visitors.*
import org.jetbrains.kotlin.name.*
import org.jetbrains.kotlin.load.kotlin.JvmPackagePartSource

private val BRIDGES = PROXY_API_PACKAGES.map { FqName("$it.ProxyBridge") }

// Pass constructors through generated inline overloads. Kotlin's normal backend
// loads and inlines their bodies, including bodies coming from KLIB dependencies.
internal fun generateFactoryBridges(module: IrModuleFragment, context: IrPluginContext, configuration: CompilerConfiguration) {
    val fromFile = module.files.firstOrNull() ?: return
    val annotation = BRIDGES.firstNotNullOfOrNull { context.proxyFindClass(ClassId.topLevel(it), fromFile) } ?: return
    val markerPackage = annotation.owner.fqNameWhenAvailable!!.parent().asString()
    val required = context.proxyFindClass(ClassId.topLevel(FqName("$markerPackage.ProxyCompilerRequired")), fromFile)
        ?: throw ProxyResolutionException("Missing ProxyCompilerRequired marker; rebuild the prototype API")
    val handlerType = context.proxyFindClass(ClassId.topLevel(FqName("com.elianfabian.kproxyable.ProxyHandler")), fromFile)!!.defaultType
    val function1 = context.irBuiltIns.functionN(1)
    fun factoryType(type: IrType) = function1.symbol.typeWith(handlerType, type)
    fun metadata(function: IrSimpleFunction): BridgeInfo? {
        val annotations = function.annotations.filter { it.proxyAnnotationClass().owner.fqNameWhenAvailable in BRIDGES }
        if (annotations.isEmpty()) return null
        val infos = annotations.map { call ->
            if (call.proxyValueArgumentsCount != 3) throw ProxyResolutionException("Invalid proxy bridge metadata layout on ${function.fqNameWhenAvailable}; rebuild the library with a compatible plugin")
            validateBridgeInfo(function,
                CompilerCompat.constantValue(call.proxyGetValueArgument(0)) as? Int,
                CompilerCompat.constantValue(call.proxyGetValueArgument(1)) as? String,
                CompilerCompat.constantValue(call.proxyGetValueArgument(2)) as? String,
            )
        }.distinct()
        if (infos.size != 1) throw ProxyResolutionException("Conflicting proxy bridge metadata on ${function.fqNameWhenAvailable}")
        return infos.single()
    }

    val functions = mutableListOf<IrSimpleFunction>()
    module.acceptVoid(object : ProxyVisitorVoid() {
        override fun visitElement(element: IrElement) { element.acceptChildrenVoid(this) }
        override fun visitSimpleFunction(declaration: IrSimpleFunction) {
            functions += declaration
            super.visitSimpleFunction(declaration)
        }
    })
    val needed = hashMapOf<IrSimpleFunction, Set<Int>>()
    val visiting = hashSetOf<IrSimpleFunction>()
    fun requirements(function: IrSimpleFunction): Set<Int> {
        needed[function]?.let { return it }
        metadata(function)?.let { return it.indices.toSet() }
        if (!function.isInline || !visiting.add(function)) return emptySet()
        val indices = linkedSetOf<Int>()
        fun consume(type: IrType?) {
            val symbol = type?.classifierOrNull
            val index = function.typeParameters.indexOfFirst { it.symbol == symbol && it.isReified }
            if (index >= 0) indices += index
        }
        function.body?.acceptVoid(object : ProxyVisitorVoid() {
            override fun visitElement(element: IrElement) { element.acceptChildrenVoid(this) }
            override fun visitCall(expression: IrCall) {
                val callee = expression.symbol.owner
                if (callee.isProxyEntryPoint()) consume(expression.proxyGetTypeArgument(0))
                else requirements(callee).forEach { consume(expression.proxyGetTypeArgument(it)) }
                super.visitCall(expression)
            }
        })
        visiting.remove(function)
        needed[function] = indices
        return indices
    }
    functions.forEach { requirements(it) }
    val bridges = hashMapOf<IrSimpleFunction, IrSimpleFunction>()
    val scopes = hashMapOf<IrSimpleFunction, Map<IrClassifierSymbol, IrValueParameter>>()
    val infos = hashMapOf<IrSimpleFunction, BridgeInfo>()
    functions.forEach { original ->
        if (metadata(original) != null || original.name.asString().startsWith("__kproxy_")) return@forEach
        val indices = needed[original].orEmpty().sorted()
        if (indices.isEmpty()) return@forEach
        val info = BridgeInfo(bridgeName(original, indices), indices)
        val bridge = CompilerCompat.copyFunction(original)
        // A cloned getter becomes an ordinary helper, not another accessor of
        // the original property. Keeping that link creates an orphan accessor.
        bridge.correspondingPropertySymbol = null
        bridge.name = Name.identifier(info.name)
        // The helper has another name and additional parameters; it is not an operator/infix declaration.
        bridge.isOperator = false
        bridge.isInfix = false
        bridge.isTailrec = false
        CompilerCompat.resetInlineIdentity(bridge)
        // The metadata registrar in 2.0.21 does not export extension receivers.
        // Encode that receiver as an explicit first argument of the generated helper.
        bridge.proxyExtensionReceiverParameter?.let { receiver ->
            bridge.proxyExtensionReceiverParameter = null
            receiver.name = Name.identifier("__extensionReceiver")
            receiver.origin = IrDeclarationOrigin.DEFINED
            bridge.proxyValueParameters = listOf(receiver) + bridge.proxyValueParameters
            CompilerCompat.renumberParameters(bridge)
        }
        bridge.metadata = null
        bridge.overriddenSymbols = emptyList()
        // A helper is a new declaration: copying @JvmName can collide with the
        // original method, and public API annotations do not describe the helper.
        // PublishedApi still matters for internal declarations used by inline code.
        bridge.annotations = bridge.annotations.filter {
            it.proxyAnnotationClass().owner.fqNameWhenAvailable?.asString() == "kotlin.PublishedApi"
        }
        bridge.proxyValueParameters.forEach { it.annotations = emptyList() }
        bridge.typeParameters.forEach { it.annotations = emptyList() }
        // Exported for IR consumers, hidden from normal Kotlin source resolution.
        if (CompilerCompat.supportsMetadataAnnotationExpressions) {
            val deprecated = context.proxyFindClass(ClassId.topLevel(FqName("kotlin.Deprecated")), fromFile)
                ?: throw ProxyResolutionException("Missing kotlin.Deprecated")
            val level = context.proxyFindClass(ClassId.topLevel(FqName("kotlin.DeprecationLevel")), fromFile)
                ?: throw ProxyResolutionException("Missing kotlin.DeprecationLevel")
            val hidden = level.owner.declarations.filterIsInstance<IrEnumEntry>().single { it.name.asString() == "HIDDEN" }
            bridge.annotations += proxyAnnotation(bridge, deprecated).apply {
                proxyPutValueArgument(0, IrConstImpl.string(startOffset, endOffset, context.irBuiltIns.stringType, "KProxyable compiler bridge; use the original function"))
                proxyPutValueArgument(2, IrGetEnumValueImpl(startOffset, endOffset, level.owner.defaultType, hidden.symbol))
            }
        }
        val parameters = indices.associate { index ->
            val type = bridge.typeParameters[index]
            type.symbol as IrClassifierSymbol to bridge.addValueParameter("__proxyFactory$index", factoryType(type.defaultType)).apply { isCrossinline = true }
        }
        scopes[bridge] = parameters
        bridges[original] = bridge
        infos[original] = info
        (original.parent as IrDeclarationContainer).declarations += bridge
        if (original.visibility != DescriptorVisibilities.PRIVATE && original.visibility != DescriptorVisibilities.LOCAL) {
            context.metadataDeclarationRegistrar.registerFunctionAsMetadataVisible(bridge)
        }
        val marker = proxyAnnotation(original, annotation).apply {
            proxyPutValueArgument(0, IrConstImpl.int(startOffset, endOffset, context.irBuiltIns.intType, BRIDGE_PROTOCOL_VERSION))
            proxyPutValueArgument(1, IrConstImpl.string(startOffset, endOffset, context.irBuiltIns.stringType, info.name))
            proxyPutValueArgument(2, IrConstImpl.string(startOffset, endOffset, context.irBuiltIns.stringType, indices.joinToString(",")))
        }
        val requiresPlugin = proxyAnnotation(original, required)
        context.metadataDeclarationRegistrar.addMetadataVisibleAnnotationsToElement(original, marker, requiresPlugin)
    }
    fun resolve(function: IrSimpleFunction, info: BridgeInfo, fromFile: IrFile): IrSimpleFunction {
        bridges[function]?.let { return it }
        val parent = function.parent
        val id = if (parent is IrClass) CallableId(parent.classId!!, Name.identifier(info.name))
            else CallableId((parent as IrPackageFragment).packageFqName, Name.identifier(info.name))
        val candidates = context.proxyFindFunctions(id, fromFile).map { it.owner }
        // Metadata registrars can expose a package-level helper in several JVM
        // package parts. Only the original function's part owns its bytecode.
        val jvmSource = function.containerSource as? JvmPackagePartSource
        val samePart = if (jvmSource == null) candidates else candidates.filter {
            (it.containerSource as? JvmPackagePartSource)?.className == jvmSource.className
        }
        // K2 2.0.21 can expose identical metadata candidates more than once.
        // Reject genuinely different signatures; retain one identical declaration.
        val compatible = samePart.filter { isCompatibleBridge(function, it, info) }.distinctBy { bridgeSignature(it) }
        if (candidates.isNotEmpty() && compatible.isEmpty()) throw ProxyResolutionException("Incompatible proxy bridge signature ${info.name}; rebuild the library with a compatible plugin")
        return compatible.singleOrNull()
            ?: throw ProxyResolutionException("Missing or ambiguous proxy bridge ${info.name}; rebuild the library with a compatible plugin")
    }
    module.transformChildrenVoid(object : IrElementTransformerVoidWithContext() {
        fun scope(): Map<IrClassifierSymbol, IrValueParameter> = allScopes.mapNotNull { scopes[it.irElement] }.lastOrNull().orEmpty()
        fun builder() = DeclarationIrBuilder(context, currentScope!!.scope.scopeOwnerSymbol)
        fun factory(type: IrType): IrExpression {
            scope()[type.classifierOrNull]?.let { return builder().irGet(it) }
            val parent = allScopes.map { it.irElement }.filterIsInstance<IrDeclarationParent>().lastOrNull() ?: currentFile
            val lambda = context.irFactory.buildFun {
                name = SpecialNames.ANONYMOUS
                returnType = type
                visibility = DescriptorVisibilities.LOCAL
                origin = IrDeclarationOrigin.LOCAL_FUNCTION_FOR_LAMBDA
            }.apply { this.parent = parent }
            val handler = lambda.addValueParameter("handler", handlerType)
            val target = proxyClass(context, type, currentFile)
            val args = (type as IrSimpleType).arguments.map { it.typeOrNull ?: context.irBuiltIns.nothingType }
            lambda.body = DeclarationIrBuilder(context, lambda.symbol).irBlockBody {
                +irReturn(irCallConstructor(target.constructors.single().symbol, args).apply { proxyPutValueArgument(0, irGet(handler)) })
            }
            return IrFunctionExpressionImpl(-1, -1, factoryType(type), lambda, IrStatementOrigin.LAMBDA)
        }
        override fun visitCall(expression: IrCall): IrExpression {
            val call = super.visitCall(expression) as IrCall
            val callee = call.symbol.owner
            if (callee.isProxyEntryPoint()) {
                val parameter = scope()[call.proxyGetTypeArgument(0)?.classifierOrNull] ?: return call
                val invocation = builder().irCall(function1.functions.single { it.name.asString() == "invoke" }.symbol, call.type).apply {
                    proxyDispatchReceiver = builder().irGet(parameter)
                    proxyPutValueArgument(0, call.proxyGetValueArgument(0))
                }
                return preserveProxyReceiver(call, invocation)
            }
            val info = infos[callee] ?: metadata(callee) ?: return call
            val types = info.indices.map { call.proxyGetTypeArgument(it)!! }
            if (types.any { it.classOrNull == null && it.classifierOrNull !in scope() }) return call
            return try {
                IrCallImpl.fromSymbolOwner(call.startOffset, call.endOffset, call.type, resolve(callee, info, currentFile).symbol).apply {
                    proxyDispatchReceiver = call.proxyDispatchReceiver
                    val receiverOffset = if (callee.proxyExtensionReceiverParameter != null) 1 else 0
                    if (receiverOffset == 1) proxyPutValueArgument(0, call.proxyExtensionReceiver)
                    for (i in 0 until call.proxyTypeArgumentsCount) proxyPutTypeArgument(i, call.proxyGetTypeArgument(i))
                    for (i in 0 until call.proxyValueArgumentsCount) proxyPutValueArgument(receiverOffset + i, call.proxyGetValueArgument(i))
                    types.forEachIndexed { i, type -> proxyPutValueArgument(receiverOffset + call.proxyValueArgumentsCount + i, factory(type)) }
                }
            } catch (error: ProxyResolutionException) {
                configuration.proxyMessageCollector().report(CompilerMessageSeverity.ERROR, error.message!!)
                call
            }
        }
    })
}
