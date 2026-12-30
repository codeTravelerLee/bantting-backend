plugins {
    // Java 25 툴체인을 자동으로 받아옴 (로컬 JDK가 21이어도 빌드 가능)
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "bantting-backend"
