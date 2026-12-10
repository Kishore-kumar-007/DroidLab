# Third-party licenses

The project-wide DroidLab license is pending. This inventory identifies the terms reported by the checkpoint’s dependency metadata. Each dependency retains its upstream terms.

| Component | Use | License |
| --- | --- | --- |
| Gradle wrapper 8.9 | Checked-in wrapper scripts and JAR | Apache License 2.0. The Gradle distribution license and notice are retained in [gradle/wrapper](../gradle/wrapper/). |
| AndroidX, including Compose, Material 3, Activity, Lifecycle, DataStore, Room runtime and SQLite | Android runtime libraries | Apache License 2.0 |
| Kotlin runtime, JetBrains annotations and Kotlin coroutines | Language and concurrency runtime | Apache License 2.0 |
| Square Okio 3.4.0 | DataStore dependency | Apache License 2.0 |
| Guava ListenableFuture 1.0 | AndroidX dependency | Apache License 2.0, inherited from the Guava parent POM |
| Android Gradle Plugin and Kotlin Gradle plugin | Build tooling | Apache License 2.0 |
| Room compiler 2.6.1 | Build-time annotation processor | Apache License 2.0. Its POM also declares a BSD license for ANTLR. |
| JUnit 4.13.2 and Hamcrest Core 1.3 | Host unit testing | Eclipse Public License 1.0 and New BSD License, respectively |

The runtime entries were checked against the resolved `debugRuntimeClasspath` and cached Maven metadata. The tagged source retains the wrapper’s [LICENSE](../gradle/wrapper/LICENSE) and [NOTICE](../gradle/wrapper/NOTICE). The APK release includes a separate third-party license and attribution attachment. Planned-module research references do not add those projects as dependencies.
