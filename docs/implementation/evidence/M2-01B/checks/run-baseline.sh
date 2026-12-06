#!/usr/bin/env bash
set -eu
java_bin="${JAVA_HOME:?Set JAVA_HOME to JDK 25}/bin/java"
gradle_cache="${GRADLE_USER_HOME:-$HOME/.gradle}"
gradle_lib="$(find "$gradle_cache/wrapper/dists/gradle-9.6.0-bin" -type d -path '*/gradle-9.6.0/lib' -print -quit)"
kotlin_cache="$gradle_cache"/caches/modules-2/files-2.1/org.jetbrains.kotlinx
json="$(find "$kotlin_cache/kotlinx-serialization-json-jvm/1.8.1" -name 'kotlinx-serialization-json-jvm-1.8.1.jar' -print -quit)"
core="$(find "$kotlin_cache/kotlinx-serialization-core-jvm/1.8.1" -name 'kotlinx-serialization-core-jvm-1.8.1.jar' -print -quit)"
classes=build/m2-01/candidate/app/build/intermediates/built_in_kotlinc/debug/compileDebugKotlin/classes
"$java_bin" -cp "$classes:build/m2-01/candidate/app/build/intermediates/compile_and_runtime_r_class_jar/debug/processDebugResources/R.jar:$gradle_lib/*:$json:$core" docs/implementation/evidence/M2-01B/checks/Baseline.java
