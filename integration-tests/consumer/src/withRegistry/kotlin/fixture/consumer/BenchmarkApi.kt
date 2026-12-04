package fixture.consumer

import com.elianfabian.kproxyable.*
import fixture.library.*

private val benchmarkHandler = object : ProxyHandler {
    override fun onCall(function: FunctionDescriptor, args: List<Any?>): Any? = args.firstOrNull()
    override suspend fun onSuspendCall(function: FunctionDescriptor, args: List<Any?>): Any? = args.firstOrNull()
    override fun onGetProperty(property: PropertyDescriptor): Any? = false
    override fun onSetProperty(property: PropertyDescriptor, value: Any?) = Unit
    override fun onEquals(other: Any?) = false
    override fun onHashCode() = 0
    override fun onToString() = "benchmark"
}

public fun benchmarkDirect(): Any = proxy<Service>(benchmarkHandler)
public fun benchmarkRegistry(): Any = Registry.create<Service>(benchmarkHandler)
public fun benchmarkConstructor(): Any = _ServiceProxy(benchmarkHandler)
