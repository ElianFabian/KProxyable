package fixture.consumer
import com.elianfabian.kproxyable.*
@KProxyable
public interface LocalService { public fun echo(value: String): String }
public fun local(handler: ProxyHandler): LocalService = KProxy.create<LocalService>(handler)
