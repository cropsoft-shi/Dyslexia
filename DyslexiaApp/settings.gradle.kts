//pluginManagement {
//    repositories {
//
////        maven {
////            // 添加Mob Maven地址
////            url = uri("https://jitpack.io");
////            url = uri("https://mvn.mob.com/android")
////        //   url = uri("https://chaquo.com/maven" )
////        }
//        maven { url =uri("https://jitpack.io")}
//        maven { url =uri("https://chaquo.com/maven")}
//
//        google()
//        mavenCentral()
//        gradlePluginPortal()
//
//    }
//}
//
//dependencyResolutionManagement {
//    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
//    //repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)
//    repositories {
////        maven {
////            url = uri("https://jitpack.io");
////            url = uri("https://mvn.mob.com/android")
////        //    url = uri("https://chaquo.com/maven" )
////        }
//        maven { url =uri("https://jitpack.io")}
//        maven { url =uri("https://chaquo.com/maven")}
//
//
//        google()
//        mavenCentral()
//    }
//}

pluginManagement {
    repositories {
        maven { url = uri("https://jitpack.io") }
        maven { url = uri("https://chaquo.com/maven") }
        maven { url = uri("https://maven.aliyun.com/repository/public") } // 添加阿里云 Maven 仓库地址

        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        maven { url = uri("https://jitpack.io") }
        maven { url = uri("https://chaquo.com/maven") }
        maven { url = uri("https://maven.aliyun.com/repository/public") } // 添加阿里云 Maven 仓库地址

        google()
        mavenCentral()
    }
}

rootProject.name = "DyslexiaApp"
include(":app")