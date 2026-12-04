@file:OptIn(org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI::class)
package com.elianfabian.kproxyable.prototype.compiler

import java.security.MessageDigest
import org.jetbrains.kotlin.ir.declarations.*
import org.jetbrains.kotlin.ir.symbols.*
import org.jetbrains.kotlin.ir.types.*
import org.jetbrains.kotlin.ir.util.*

internal const val BRIDGE_PROTOCOL_VERSION = 1
internal data class BridgeInfo(val name: String, val indices: List<Int>)

/** Length-prefixed semantic fields: independent of source offsets, names of parameters and bodies. */
internal fun bridgeSignature(function: IrSimpleFunction, includeName: Boolean = true, parameterLimit: Int = function.proxyValueParameters.size, normalizeExtension: Boolean = false): String {
    fun field(value: String) = "${value.length}:$value"
    fun type(value: IrType): String = when (value) {
        is IrDynamicType -> "D"
        is IrSimpleType -> {
            val classifier = when (val symbol = value.classifier) {
                is IrClassSymbol -> "C" + field(symbol.owner.fqNameWhenAvailable?.asString()
                    ?: throw ProxyResolutionException("Cannot export a bridge containing a local classifier"))
                is IrTypeParameterSymbol -> {
                    val own = function.typeParameters.indexOfFirst { it.symbol == symbol }
                    if (own >= 0) "M$own" else {
                        val owner = symbol.owner.parent
                        val id = (owner as? IrClass)?.fqNameWhenAvailable?.asString()
                            ?: throw ProxyResolutionException("Cannot export an out-of-scope type parameter in a proxy bridge")
                        "P" + field(id) + symbol.owner.index
                    }
                }
                else -> throw ProxyResolutionException("Unsupported classifier in proxy bridge")
            }
            "S" + field(classifier) + field(value.nullability.name) + value.arguments.joinToString(prefix = "[", postfix = "]", separator = "") {
                when (it) {
                    is IrStarProjection -> "*"
                    is IrTypeProjection -> field(it.variance.name) + field(type(it.type))
                }
            }
        }
        else -> throw ProxyResolutionException("Unsupported type in proxy bridge signature")
    }
    val parameters = (if (normalizeExtension) listOfNotNull(function.proxyExtensionReceiverParameter) else emptyList()) + function.proxyValueParameters.take(parameterLimit)
    return buildString {
        append("kproxy-bridge-signature-v1;")
        if (includeName) append(field(function.fqNameWhenAvailable?.asString() ?: function.name.asString()))
        append(field(function.isSuspend.toString()))
        append(field(function.proxyContextReceiverCount.toString()))
        append(field(function.proxyDispatchReceiverParameter?.type?.let(::type).orEmpty()))
        append(field(if (normalizeExtension) "" else function.proxyExtensionReceiverParameter?.type?.let(::type).orEmpty()))
        append(field(function.typeParameters.size.toString()))
        function.typeParameters.forEach {
            append(field(it.isReified.toString()))
            append(field(it.superTypes.joinToString(separator = "") { bound -> field(type(bound)) }))
        }
        append(field(parameters.size.toString()))
        parameters.forEach {
            append(field(type(it.type)))
            append(field(it.varargElementType?.let(::type).orEmpty()))
            append(field(it.isCrossinline.toString()))
            append(field(it.isNoinline.toString()))
        }
        append(field(type(function.returnType)))
    }
}

internal fun bridgeName(function: IrSimpleFunction, indices: List<Int>): String {
    val signature = bridgeSignature(function) + ";factories=" + indices.joinToString(",")
    val digest = MessageDigest.getInstance("SHA-256").digest(signature.toByteArray(Charsets.UTF_8))
        .joinToString("") { (it.toInt() and 255).toString(16).padStart(2, '0') }
    val readable = function.name.asString().map { if (it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it == '_') it else '_' }.joinToString("").take(40)
    return "__kproxy_v1_${readable}_$digest"
}

internal fun validateBridgeInfo(function: IrSimpleFunction, version: Int?, name: String?, parameters: String?): BridgeInfo {
    fun invalid(reason: String): Nothing = throw ProxyResolutionException("Invalid proxy bridge metadata on ${function.fqNameWhenAvailable}: $reason")
    if (version != BRIDGE_PROTOCOL_VERSION) invalid("unsupported protocol version $version; expected $BRIDGE_PROTOCOL_VERSION. Rebuild the library with a compatible plugin")
    if (name == null || !Regex("__kproxy_v1_[A-Za-z0-9_]+_[0-9a-f]{64}").matches(name)) invalid("invalid bridge name")
    if (parameters.isNullOrEmpty()) invalid("factory indices must not be empty")
    val indices = parameters.split(',').map { it.toIntOrNull() ?: invalid("invalid factory index") }
    if (indices != indices.distinct().sorted() || indices.joinToString(",") != parameters) invalid("factory indices must be unique, sorted and canonical")
    if (!function.isInline || indices.any { it !in function.typeParameters.indices || !function.typeParameters[it].isReified }) invalid("factory indices must reference reified parameters of an inline function")
    return BridgeInfo(name, indices)
}

/** Validate the prefix and every injected factory before constructing a call to binary code. */
internal fun isCompatibleBridge(original: IrSimpleFunction, candidate: IrSimpleFunction, info: BridgeInfo): Boolean {
    val prefixCount = original.proxyValueParameters.size + if (original.proxyExtensionReceiverParameter != null) 1 else 0
    if (!candidate.isInline || candidate.typeParameters.size != original.typeParameters.size ||
        candidate.proxyValueParameters.size != prefixCount + info.indices.size) return false
    if (bridgeSignature(original, includeName = false, normalizeExtension = true) !=
        bridgeSignature(candidate, includeName = false, parameterLimit = prefixCount)) return false
    return info.indices.withIndex().all { (offset, index) ->
        val parameter = candidate.proxyValueParameters[prefixCount + offset]
        val type = parameter.type as? IrSimpleType ?: return@all false
        if (!parameter.isCrossinline || parameter.isNoinline || parameter.varargElementType != null || type.isMarkedNullable()) return@all false
        if ((type.classifier as? IrClassSymbol)?.owner?.fqNameWhenAvailable?.asString() != "kotlin.Function1" || type.arguments.size != 2) return@all false
        val input = type.arguments[0].typeOrNull as? IrSimpleType ?: return@all false
        val output = type.arguments[1].typeOrNull as? IrSimpleType ?: return@all false
        (input.classifier as? IrClassSymbol)?.owner?.fqNameWhenAvailable?.asString() == "com.elianfabian.kproxyable.ProxyHandler" &&
            !input.isMarkedNullable() && output.classifier == candidate.typeParameters[index].symbol && !output.isMarkedNullable()
    }
}
