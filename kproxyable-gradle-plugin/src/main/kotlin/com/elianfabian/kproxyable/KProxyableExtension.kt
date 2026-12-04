package com.elianfabian.kproxyable

import org.gradle.api.provider.Property

/** Options shared by the KSP tasks of a KProxyable module. */
abstract class KProxyableExtension {
    /** Generate module registries and discovery resources; true preserves the existing API. */
    abstract val generateRegistries: Property<Boolean>
}
