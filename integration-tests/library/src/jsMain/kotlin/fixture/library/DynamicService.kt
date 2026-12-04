package fixture.library

import com.elianfabian.kproxyable.KProxyable

@KProxyable
public interface DynamicService {
    public fun echo(value: dynamic): dynamic
}
