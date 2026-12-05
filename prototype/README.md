> Historical prototype notes. The public API now uses direct construction only;
> registry and compatibility statements below describe the earlier experiments.
> See [current setup](../docs/DIRECT_CREATION.md).

# Prototipo: creación directa de proxies

Rama: `codex/direct-proxy-compiler-prototype`.

Este directorio conserva las pruebas y los sondeos del prototipo. La integración
pública de 2.1.0 y sus límites se documentan en [DIRECT_CREATION.md](../docs/DIRECT_CREATION.md).
Las fuentes compartidas del compilador están en `kproxyable-compiler-plugin/`.

El experimento sustituye `proxy<T>(handler)` por la construcción del proxy generado
por KSP. Conserva los wrappers `inline reified`, incluidos los compilados en otras
librerías. Los módulos de prueba
experimentales solo se incluyen con `-Pkproxyable.prototype=true`.

## Estrategia actual: puentes inline con fábricas inyectadas

El código que escribe el usuario sigue siendo:

```kotlin
inline fun <reified T : Any> wrapper(handler: ProxyHandler): T {
    println("before")
    return proxy<T>(handler)
}
val service = wrapper<MyService>(handler)
```

El plugin genera una función adicional. Este es el equivalente simplificado, no
los nombres ni las firmas exactas del IR:

```kotlin
inline fun <reified T : Any> generatedWrapper(
    handler: ProxyHandler,
    create: (ProxyHandler) -> T,
): T {
    println("before")
    return create(handler)
}
```

En el consumidor transforma la llamada en el equivalente a:

```kotlin
val service = generatedWrapper<MyService>(handler) { _MyServiceProxy(it) }
```

Kotlin ya sabe cargar e inlinear esta función y su lambda en todos los backends.
El plugin no necesita cargar el cuerpo de la librería antes de tiempo. En los casos
JVM inspeccionados y en el JavaScript del consumidor, el resultado contiene el constructor y no quedan llamadas al
puente, a la fábrica ni al registro.

**La fábrica se pasa automáticamente por código generado.** El usuario no necesita
añadir parámetros a sus wrappers. Esta estrategia cambia el diseño respecto al primer
sondeo: no es un marcador JVM pendiente, sino propagación de fábricas durante compilación.
El coste es generar y exportar funciones puente adicionales.

El plugin debe aplicarse tanto en los módulos que definen wrappers genéricos como
en los consumidores. Una librería precompilada sin esos puentes no puede recuperarse
a partir de su firma. El API y todos los consumidores de este sondeo se compilan con
el plugin.

## Implementación

- `ProxyRegistrar.kt` sustituye las llamadas con tipo concreto por constructores.
- `FactoryBridges.kt` analiza qué parámetros reificados necesitan una fábrica,
  genera puentes y reescribe las llamadas. Los parámetros reificados que no se usan
  para crear proxies no necesitan una fábrica.
- `ProxyBridge` es una anotación binaria versionada con el nombre del puente y los índices de
  esos parámetros. El consumidor puede leerla aunque no tenga el cuerpo original.
- Los puentes se exportan mediante `registerFunctionAsMetadataVisible` y la anotación
  mediante `addMetadataVisibleAnnotationsToElement`. Son APIs experimentales del compilador.
- Las fábricas generadas son `crossinline`: pueden capturarse en una lambda devuelta
  por el wrapper. Hay pruebas que invocan esa lambda dos veces y comprueban que
  produce dos proxies diferentes.
- Un wrapper que llama a otro propaga las fábricas. Si el tipo ya es concreto,
  el plugin proporciona una lambda que llama al constructor generado.
- Los puentes no conservan `operator`, `infix` ni `tailrec`: tienen otro nombre y
  parámetros adicionales. El registrar de Kotlin 2.0.21 no exporta receptores de
  extensión, por lo que el helper los convierte en un primer argumento ordinario.
  El consumidor y el validador de firmas usan la misma disposición. Hay pruebas
  positivas de extensiones `infix` y miembros `operator` desde artefactos independientes.
- El puente recibe identidad propia (`attributeOwnerId`): compartir la identidad de
  la función original rompía el tratamiento de continuaciones JVM en funciones suspend.
- `BridgeProtocol.kt` calcula nombres `__kproxy_v1_<nombre>_<SHA-256>` a partir de
  una firma estructural: tipos, receptores, bounds, flags de parámetros, resultado
  e índices de las fábricas. No utiliza `render()`, offsets, cuerpos ni nombres de
  parámetros de valor o de tipo. Los campos se codifican con su longitud.
- La deduplicación también usa esa firma estructural. Antes de construir una llamada
  se comparan las firmas originales y se validan todos los parámetros de fábrica,
  incluidos `crossinline`, el handler y el parámetro de tipo devuelto.
- El lector rechaza versiones desconocidas, índices no canónicos, layouts inválidos
  y puentes ausentes o incompatibles mediante diagnósticos de compilación.

Las funciones originales se conservan. El cuerpo normal de `proxy<T>()` lanza una
excepción: no existe una búsqueda de respaldo que pueda hacer pasar las pruebas sin
transformación. `KProxyFactory.create` conserva su despacho virtual y sus overrides.

## Resultado comprobado

Probado con **Kotlin 2.0.21 / KSP 2.0.21-1.0.28**, en Windows y Ubuntu/WSL. El componente predeterminado está compilado
contra esa versión exacta. También se compilan variantes para 2.0.0, 2.1.21, 2.2.21, 2.3.21 y 2.4.21.
Son versiones exactas verificadas, no todo el intervalo entre ellas. La cobertura adicional
de navegadores, Linux y Native optimizado se ejecuta con el compilador base 2.0.21.

| Caso | JVM | JS / Node | Wasm / Node | Native / MinGW x64 |
| --- | --- | --- | --- | --- |
| Constructor de proxy local | Sí | Sí | Sí | Sí |
| Proxy generado de una dependencia | Sí | Sí | Sí | Sí |
| Wrappers locales encadenados | Sí | Sí | Sí | Sí |
| Wrapper reificado de otra librería | Sí | Sí | Sí | Sí |
| Dos wrappers de dependencia encadenados | Sí | Sí | Sí | Sí |
| Varios tipos reificados y tipos reificados sin uso de proxy | Sí | Sí | Sí | Sí |
| Alias, estrellas, interfaces anidadas y bounds simples | Sí | Sí | Sí | Sí |
| Defaults, noinline, referencias a funciones y retornos no locales | Sí | Sí | Sí | Sí |
| Funciones miembro, infix, operator, try/finally y suspensión real | Sí | Sí | Sí | Sí |

**259 ejecuciones positivas** del contrato: 37 tests en siete entornos (JVM, JS/Node,
Wasm/Node, MinGW x64, JS/Edge, Wasm/Edge y Linux x64 en Ubuntu/WSL). Además, los
37 tests se ejecutan en binarios Native optimizados de release tanto en Windows como
en Linux: otras 74 ejecuciones. Se han retirado las antiguas
pruebas que esperaban fallos fuera de JVM. Las referencias a funciones también son
positivas: ya no se usa el inlining anticipado que obligaba a rechazarlas.

Además, nueve compilaciones negativas JVM verifican errores legibles y sin crashes
para destinos inválidos, proxies ausentes, versiones desconocidas, índices inválidos,
puentes inexistentes y firmas binarias incompatibles. El verificador de bytecode
comprueba los constructores concretos y la ausencia de llamadas a puentes,
marcadores o registros.

El consumidor independiente ejecuta 19 tests en JVM y 18 en cada target
restante por revisión: son 146 ejecuciones positivas entre `v1` y `v2`. Cambian tanto el cuerpo como los nombres de los
parámetros del wrapper y se comprueba que el nombre binario del puente permanece igual.

No se han ejecutado plataformas Apple: requieren un host macOS. No se ha medido una mejora de
rendimiento o tamaño. KSP sigue generando proxies, descriptores y registros en los
módulos existentes: las llamadas experimentales no usan los registros, pero este
experimento aún no elimina su generación.

## Consumidor de artefactos independiente

`verify-artifact-consumer.ps1` utiliza tres builds separados:

1. El proyecto principal genera API, runtime y plugin. Copia sus JAR/KLIB al directorio
   `build/prototype-consumer-artifacts`.
2. `wrapper-library` compila otro wrapper usando solo esos artefactos. No tiene KSP,
   fuentes del productor ni dependencias de proyecto.
3. `consumer` compila y ejecuta llamadas directas, wrappers locales, wrappers de API
   y el wrapper de la segunda librería, también usando solo artefactos.

El script compila la librería wrapper con revisión `v1`, ejecuta los cuatro targets,
la recompila con revisión `v2`, reemplaza sus binarios y vuelve a ejecutar el consumidor
**sin modificar sus fuentes**. Comprueba en los XML de cada target que realmente se
observó la revisión nueva. No fuerza recompilar el consumidor: sus entradas binarias
deben invalidar las tareas correspondientes. Es una prueba de consumo e invalidación
de artefactos locales; no publica a Maven Central.

## Consumo Maven con metadatos KMP

`verify-maven-consumer.ps1` publica exclusivamente en `build/prototype-maven-repository`.
El init script `local-publish.init.gradle.kts` usa el grupo de pruebas
`com.elianfabian.kproxyable.probe` y la versión `0.0.0-local`; no modifica las
coordenadas del proyecto en disco ni invoca tareas de Maven Central.

1. Publica API y runtime: metadatos raíz y variantes JVM, JS, Wasm y MinGW.
2. `published-wrapper` declara una dependencia `commonMain.api` por coordenadas a la API,
   compila otro wrapper y publica sus metadatos y variantes al mismo repositorio local.
3. `maven-consumer` depende únicamente de `published-wrapper` por coordenadas en
   `commonMain`. Recibe API y runtime de forma transitiva. No usa JAR/KLIB por ruta,
   dependencias de proyecto, KSP ni fuentes de las bibliotecas.
4. `verifyPublishedDependencies` comprueba las coordenadas y versiones resueltas en
   cada classpath. `compileCommonMainKotlinMetadata` verifica los metadatos comunes.
   Una función de `commonMain` crea el proxy, y los tests la ejecutan en cada target.

Son 77 ejecuciones por versión del consumidor (20 JVM y 19 por cada otro target).
API y runtime se producen con 2.0.21; la biblioteca intermedia y el consumidor se
compilan con la versión seleccionada, incluyendo 2.0.0, 2.0.21, 2.1.21, 2.2.21, 2.3.21 y 2.4.21.
Los informes XML se conservan por versión en `build/prototype-maven-results/`.
El compilador se selecciona por versión mediante el plugin Gradle. El propio plugin
Gradle todavía se carga desde `includeBuild`; esta prueba no valida su publicación remota.

## Casos adicionales del lenguaje y optimización

`ExtendedContractTest` añade bounds recursivos (`T : Comparable<T>`), un override
inline que conserva el despacho de interfaz, miembros inline heredados, un getter
inline genérico, varargs con orden observable, resultado nullable y varias creaciones
sin caché. Los siete casos aplicables a `ExternalService` se repiten desde los
consumidores independientes y Maven, cruzando una frontera binaria real.

Las anotaciones del protocolo y de requisito del plugin admiten `PROPERTY_GETTER`,
además de `FUNCTION`. La compilación de getters no depende de crear instancias por reflexión.

`-Pprototype.optimized=true` añade un binario Native de test `RELEASE` y su ejecución
`mingwX64OptimizedTest`/`linuxX64OptimizedTest`. El contrato esperado es el mismo que
con debug. Los tests de navegador usan Karma y Edge en modo ChromeHeadless; Node
se prueba por separado.

`verify-linux.ps1` copia únicamente fuentes a un snapshot independiente dentro de
`build/` y ejecuta Gradle con JDK 21 en Ubuntu/WSL. Omite las propiedades locales,
la clave de firma y los criterios del daemon Windows; no comparte outputs Gradle/Kotlin
con la compilación Windows. Las pruebas Native corren en Linux, no mediante emulación
Windows. Esto no sustituye pruebas en máquinas Apple ni en dispositivos Android/iOS.

## Aplicación mediante Gradle

`prototype/gradle-plugin` implementa `KotlinCompilerPluginSupportPlugin` y registra
el identificador `io.github.elianfabian.kproxyable.prototype`.

```kotlin
plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("io.github.elianfabian.kproxyable.prototype")
}
```

La aplicación es explícita. `proxy<T>()` requiere el marcador de opt-in
`ProxyCompilerRequired`; el plugin añade ese opt-in a las compilaciones. Los wrappers
exportados que necesitan fábricas reciben también el marcador en sus metadatos. Si
falta el plugin en un productor o consumidor, el frontend informa de su requisito
antes de ejecutar el cuerpo provisional. Un opt-in escrito manualmente no sustituye
al plugin: el stub de error sigue existiendo para las llamadas sin transformar.

Los módulos del repositorio sustituyen la dependencia
por `:prototype-compiler`; los builds independientes resuelven un artefacto con POM
en un repositorio Maven local del experimento. KGP gestiona el classpath y las
entradas de compilación en JVM, JS, Wasm y Native. No se inyecta `-Xplugin` manualmente.
El plugin publicado de KSP y registros no se modifica.

También se ha ejecutado `:prototype-api:compileCommonMainKotlinMetadata`. Esa
compilación no aplica la transformación IR, pero recibe el opt-in a nivel de proyecto
para poder analizar las llamadas al API protegido.

Este plugin experimental solo está disponible mediante los `includeBuild` de los
fixtures; no está publicado.

El plugin comprueba la versión de KGP antes de cargar el componente de compilador.
Por defecto admite exactamente 2.0.0, 2.0.21, 2.1.21, 2.2.21, 2.3.21 y 2.4.21 con componentes distintos. `kproxyable.prototype.allowUntestedKotlin=true` sirve
para sondeos explícitos, no para declarar soporte.

## Soporte investigado para Kotlin 2.0.0

La variante compilada contra `kotlin-compiler-embeddable:2.0.0` pasa las 73 ejecuciones del
consumidor independiente: 19 JVM y 18 en cada target JS, Wasm y MinGW. Consume
las mismas bibliotecas binarias producidas con 2.0.21. El selector Gradle usa
`1.0-prototype-kotlin-2.0.0` para Kotlin 2.0.0 y el artefacto predeterminado para 2.0.21.

El primer fallo del jar 2.0.21 era `ReferencedSymbolRemapper`. La función inline
`deepCopyWithSymbols` incrustaba una llamada al constructor de un remapeador ausente
en 2.0.0. Ahora se delega su inicialización al compilador anfitrión mediante
`DeepCopyIrTreeWithSymbols(remapper, null, null)`.

Eso no basta para compartir un solo jar: los helpers `BuildersKt` y los constructores
de `IrFunctionExpressionImpl` cambiaron entre esos parches. Compilar contra 2.0.0
resuelve el caso antiguo, pero ese jar intenta cargar `IrFunctionExpressionImplKt`
cuando se ejecuta en 2.0.21. Son necesarias dos compilaciones del mismo código.
También se usa la clave de configuración del colector de mensajes que existe en ambos.

`verify-kotlin-2.0.0.ps1` crea un repositorio aislado, compila la variante con
`-Pprototype.compilerBaseline=2.0.0`, ejecuta los cuatro targets sin bypass del guard
y restaura el jar predeterminado al terminar. No altera el repositorio de artefactos
2.0.21. Los fixtures toleran el cambio de paquete de `ExperimentalWasmDsl` y actualizan
su lock de Yarn al cambiar de toolchain.

Fuentes comparadas:
[deepCopyWithSymbols 2.0.0](https://github.com/JetBrains/kotlin/blob/v2.0.0/compiler/ir/ir.tree/src/org/jetbrains/kotlin/ir/util/DeepCopyIrTreeWithSymbols.kt),
[deepCopyWithSymbols 2.0.21](https://github.com/JetBrains/kotlin/blob/v2.0.21/compiler/ir/ir.tree/src/org/jetbrains/kotlin/ir/util/DeepCopyIrTreeWithSymbols.kt).

## Adaptaciones para Kotlin 2.1.21 y 2.2.21

`compiler-variants` es un build JVM independiente: usa la versión de Kotlin indicada
en `prototype.compilerBaseline` tanto para compilar el plugin como para su dependencia
`kotlin-compiler-embeddable`. Comparte el transformador y el protocolo con el build base.
No se usa reflexión para parchear el compilador ni se incluye su implementación en el JAR.

La primera adaptación de 2.0–2.2 introdujo estos cuatro archivos:

- `compat/legacy/CompilerCompat.kt`: Kotlin 2.0.0 y 2.0.21.
- `compat/modern/CompilerCompat.kt`: Kotlin 2.1.21 y 2.2.21.
- `compat/classic-parameters/Parameters.kt`: parámetros y llamadas de Kotlin 2.0/2.1.
- `compat/unified-parameters/Parameters.kt`: parámetros y argumentos unificados de 2.2.

En 2.1, `IrConst` deja de ser genérico, cambia el constructor de
`DeepCopyIrTreeWithSymbols`, desaparece `originalBeforeInline` y los índices de
parámetros pasan a actualizarse automáticamente. En 2.2 cambian también la interfaz
de visitantes y las APIs de parámetros/argumentos: receptores y argumentos se almacenan
juntos. Los adaptadores conservan la disposición lógica del protocolo v1.
`defaultType` se enlaza con la API correspondiente al recompilar cada artefacto.

Las pruebas con varios archivos y productores modernos detectaron dos defectos comunes:

1. Un getter clonado conservaba `correspondingPropertySymbol`. El helper ahora lo
   borra: es una función ordinaria. Esto evita el accessor huérfano que detecta
   el validador IR de 2.2 y permite serializarlo en KLIB.
2. El registrar puede exponer el mismo helper en varios package parts JVM. El resolver
   ahora selecciona los candidatos del `JvmPackagePartSource.className` de la función
   original antes de deduplicar firmas. Así el inliner busca el método en la clase
   que realmente contiene su bytecode. En JS/Native se conserva la resolución KLIB.

`wrapper-contract` añade cinco pruebas desde bibliotecas compiladas con la versión
seleccionada: receptor de extensión, miembro operator, getter inline, lambda devuelta
con instancias independientes y suspensión/resumición real. Se ejecutan además de las
pruebas que consumen los wrappers antiguos de API 2.0.21.

`verify-compiler-version.ps1` construye la variante, compila el productor y el consumidor
en dos revisiones, verifica sus resultados y conserva XML por versión/revisión/target
en `build/prototype-consumer-artifacts-<versión>/results`. Kotlin 2.1+ produce un KLIB
Native descomprimido; el script verifica su `compiler_version` y lo empaqueta. Evita
copiar accidentalmente un `.klib` antiguo que quede junto al directorio nuevo.

| Kotlin exacto | Artefacto del compilador |
| --- | --- |
| 2.0.0 | `1.0-prototype-kotlin-2.0.0` |
| 2.0.21 | `1.0-prototype` |
| 2.1.21 | `1.0-prototype-kotlin-2.1.21` |
| 2.2.21 | `1.0-prototype-kotlin-2.2.21` |
| 2.3.21 | `1.0-prototype-kotlin-2.3.21` |
| 2.4.21 | `1.0-prototype-kotlin-2.4.21` |

El plugin Gradle selecciona automáticamente el artefacto, sin activar
`allowUntestedKotlin`. Las versiones intermedias no verificadas y 2.5 siguen bloqueadas.
Esta adaptación no declara soporte de nuevas características de lenguaje, como
context parameters, ni de overrides manuales de la versión real del compilador.

## Adaptaciones para Kotlin 2.3.21 y 2.4.21

El transformador y el protocolo siguen siendo compartidos. Se añaden adaptadores por
capacidad de la API; cada JAR se compila con su versión exacta del compilador:

- `registrar-legacy/CompilerHost.kt` conserva el registrar anterior y la clave CLI
  de diagnósticos para 2.0–2.2. `registrar-modern/CompilerHost.kt` proporciona el
  `pluginId` obligatorio de 2.3 y usa `CommonConfigurationKeys.MESSAGE_COLLECTOR_KEY`.
  En 2.4 se añade el opt-in `MessageCollectorAccess` al build del componente.
- `lookup-legacy/Declarations.kt` usa las consultas anteriores. En 2.3.21/2.4.21,
  `lookup-modern/Declarations.kt` usa `finderForSource(fromFile)` para resolver clases
  y funciones dentro del contexto de la fuente. La transformación directa recorre
  el módulo con un visitor que conserva ese contexto. No se suprimen las deprecaciones
  ni se captura `NoSuchMethodError` como mecanismo de selección.
- `annotations-legacy/Annotations.kt` construye anotaciones como `IrConstructorCall`.
  En 2.4.21, `annotations-modern/Annotations.kt` usa `IrAnnotationImpl` y su
  `classSymbol`, conforme al nuevo contrato del registrar. Los campos del protocolo
  (`version`, nombre e índices de fábricas) conservan la misma representación.

La cobertura de bibliotecas independientes son 146 ejecuciones por versión: dos
revisiones por cuatro targets (19 JVM, 18 JS/Node, 18 Wasm/Node y 18 MinGW por revisión).
Las pruebas incluyen los productores de varios archivos, getters, miembros operator,
receptores, callbacks devueltos y suspensión real que se añadieron en la ronda anterior.
Maven añade otras 77 ejecuciones por versión y verifica los metadatos comunes,
las variantes resueltas y la selección automática del artefacto, sin override ni bypass.
API/runtime y los proxies base siguen producidos con 2.0.21; estas pruebas no verifican
la generación KSP ejecutándose bajo cada compilador moderno.

`verify-diagnostics.ps1 -KotlinVersion <versión>` aplica los nueve casos negativos al
consumidor independiente. Comprueba también que la nueva clave de diagnósticos produce
un error de compilación legible, en lugar de silenciar el error o provocar un crash.
Sin parámetro conserva las pruebas del build base. `verify-version-guard.ps1` usa
2.2.10, una versión intermedia no verificada: aceptar 2.2.21 no implica aceptar toda
la rama 2.2.

Gradle 8.14 permite ejecutar esta matriz, pero KGP 2.4.21 avisa de que Kotlin 2.5
necesitará al menos Gradle 8.14.4. El soporte de 2.5 requerirá actualizar y probar
esa combinación, además de volver a comprobar la API del compilador.

## Matriz histórica de compatibilidad del mismo jar

Se ejecutó el consumidor JVM con el mismo jar compilado contra Kotlin 2.0.21:

| Kotlin | Resultado JVM | Primer cambio de ABI observado |
| --- | --- | --- |
| 2.0.0 | Falla con el jar 2.0.21 | Falta `org.jetbrains.kotlin.ir.expressions.impl.BuildersKt`; la variante específica sí pasa |
| 2.0.21 | Pasa | Ninguno |
| 2.1.21 | Falla | Constructor de `DeepCopyIrTreeWithSymbols` |
| 2.2.21 | Falla | `IrTypesKt.getDefaultType(IrClassifierSymbol)` |
| 2.3.21 | Falla | Nuevo getter abstracto `CompilerPluginRegistrar.getPluginId()` |
| 2.4.21 | Falla | Nuevo getter abstracto `CompilerPluginRegistrar.getPluginId()` |

Estas cinco filas son incompatibilidades detectadas, no pruebas positivas. No se
han probado sus otros backends, porque el artefacto ya falla en JVM. En aquella ronda, el guard del
plugin se verificó aparte con 2.4.21 (ahora soportada por su variante): la configuración rechaza la versión antes de
que se produzca el `AbstractMethodError`. Las APIs siguen necesitando adaptaciones
o artefactos de compilador por versión; estabilizar el protocolo no estabiliza la ABI
interna de Kotlin.

Los logs y el resumen JSON quedan en `build/prototype-kotlin-compatibility.json`.
El sondeo permite saltar el guard solo para observar esas incompatibilidades y
restaura el consumidor JVM con 2.0.21 en su bloque `finally`.

## Reproducción

Desde la raíz, en PowerShell:

```powershell
.\gradlew.bat '-Pkproxyable.prototype=true' `
    :prototype-tests:jvmTest :prototype-tests:jsNodeTest `
    :prototype-tests:wasmJsNodeTest :prototype-tests:mingwX64Test --console=plain

# JAVA_HOME debe apuntar a un JDK con javap, o pasar -Javap <ruta absoluta>.
.\prototype\verify-bytecode.ps1
.\prototype\verify-diagnostics.ps1
.\prototype\verify-artifact-consumer.ps1
.\prototype\verify-kotlin-2.0.0.ps1
.\prototype\verify-compiler-version.ps1 -KotlinVersion 2.1.21
.\prototype\verify-compiler-version.ps1 -KotlinVersion 2.2.21
.\prototype\verify-compiler-version.ps1 -KotlinVersion 2.3.21
.\prototype\verify-compiler-version.ps1 -KotlinVersion 2.4.21
.\prototype\verify-diagnostics.ps1 -KotlinVersion 2.3.21
.\prototype\verify-diagnostics.ps1 -KotlinVersion 2.4.21
.\prototype\verify-version-guard.ps1
.\prototype\verify-missing-plugin.ps1
.\prototype\verify-browser.ps1
.\prototype\verify-linux.ps1 -Optimized
.\prototype\verify-maven-consumer.ps1
.\prototype\verify-maven-consumer.ps1 -KotlinVersion 2.0.0
.\prototype\verify-maven-consumer.ps1 -KotlinVersion 2.1.21
.\prototype\verify-maven-consumer.ps1 -KotlinVersion 2.2.21
.\prototype\verify-maven-consumer.ps1 -KotlinVersion 2.3.21
.\prototype\verify-maven-consumer.ps1 -KotlinVersion 2.4.21

.\gradlew.bat '-Pkproxyable.prototype=true' '-Pprototype.optimized=true' `
    :prototype-tests:mingwX64OptimizedTest --console=plain

# Sondeo exploratorio: devuelve error si algún compilador es incompatible.
.\prototype\verify-kotlin-compatibility.ps1
```

En Kotlin 2.0.21 se usa `-Xverify-ir=error`. Kotlin 2.0.0 no admite esa opción y
sus fixtures no la añaden: sus tests verifican ejecución, no esa comprobación IR. KGP declara el classpath del plugin como entrada de las
tareas de compilación para invalidarlas al modificar el transformador.

Suite existente, sin incluir el experimento:

```powershell
.\gradlew.bat jvmTest jsNodeTest wasmJsNodeTest mingwX64Test test `
    :kproxyable-gradle-plugin:test '-Pkproxyable.matrix=true' --console=plain
```

La suite existente terminó con `BUILD SUCCESSFUL`. También se ejecutaron sus
`jsBrowserTest`/`wasmJsBrowserTest` en Edge y `linuxX64Test` en Ubuntu/WSL.
Gradle reutiliza las tareas sin
cambios; esa comprobacion no equivale a una recompilacion limpia.

## Sondeos anteriores y por que se sustituyeron

El primer prototipo JVM usaba `JvmIrIntrinsicExtension` y marcadores reificados,
como Kotlin Serialization. Funcionaba, pero era específico de ese backend.

El segundo reutilizaba `FunctionInlining` antes de las fases normales para JS, Wasm
y Native. Funcionaban los wrappers locales, pero no los de dependencias. El sondeo
Native encontro `Fir2IrPluginContext` con una `Fir2IrLazySimpleFunction` cuyo cuerpo
era `null`, `irProviders=[]` e `irNeedsDeserialization=false`.

Anticipar el inlining también exigía reducir bloques de retorno y retirar marcas
que KLIB no aceptaba; anticipar referencias a funciones terminaba con errores de
enlace. Ambas implementaciones se han retirado a favor de los puentes comunes.
No se han incorporado trucos de reflexión para modificar las fases del compilador.

## Antes de integrar

1. Implementar y validar adaptaciones para otras versiones, empezando por 2.5.
   No quitar el guard hasta pasar su matriz. Se seleccionan artefactos específicos
   para 2.0.0, 2.0.21, 2.1.21, 2.2.21, 2.3.21 y 2.4.21.
2. Definir la política de evolución del protocolo v1 y ocultar los puentes de la API
   de uso corriente. Ahora aparecen en metadatos públicos con nombres `__kproxy_v1_*`.
3. Mantener y ampliar el contrato al añadir nuevas construcciones del lenguaje; bounds
   recursivos, overrides, getters inline, miembros heredados y varargs ya tienen pruebas.
4. Mejorar diagnósticos con posición; la omisión accidental del plugin ya se detecta mediante el marcador de opt-in.
5. Validar publicación remota y consumo desde otros equipos. La publicación y resolución
   KMP por Maven local, incluidos metadatos comunes y dependencias transitivas, ya se prueban.
   El plugin Gradle experimental sigue entrando mediante un included build.
6. Solo después, permitir prescindir de registros y discovery, y medir el beneficio.

La estrategia actual demuestra el caso multiplataforma que faltaba, conservando las
firmas que escribe el usuario. Sigue siendo un prototipo y no una API lista para publicar.

Referencias de implementación de Kotlin usadas en el sondeo:

- [Registro de declaraciones y anotaciones visibles en metadatos FIR](https://github.com/JetBrains/kotlin/blob/v2.0.21/compiler/fir/fir2ir/src/org/jetbrains/kotlin/fir/backend/Fir2IrIrGeneratedDeclarationsRegistrar.kt).
- [Contexto IR que reciben los plugins K2](https://github.com/JetBrains/kotlin/blob/v2.0.21/compiler/fir/fir2ir/src/org/jetbrains/kotlin/fir/backend/Fir2IrPluginContext.kt).
