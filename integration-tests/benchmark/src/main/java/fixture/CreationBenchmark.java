package fixture;

import fixture.consumer.BenchmarkApiKt;
import org.openjdk.jmh.annotations.*;
import java.util.concurrent.TimeUnit;

@State(Scope.Thread)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
public class CreationBenchmark {
    @Benchmark public Object direct() { return BenchmarkApiKt.benchmarkDirect(); }
    @Benchmark public Object registry() { return BenchmarkApiKt.benchmarkRegistry(); }
    @Benchmark public Object constructor() { return BenchmarkApiKt.benchmarkConstructor(); }
}
