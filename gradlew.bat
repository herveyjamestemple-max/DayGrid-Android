@rem
@rem Gradle startup script for Windows - DayGrid Android
@rem Uses portable JDK 17

@if "%DEBUG%" == "" @echo off

@rem Hardcoded paths for DayGrid Android project
set JAVA_EXE="C:\Users\GEORGE PC\Downloads\jdk17\jdk-17.0.12+7\bin\java.exe"
set WRAPPER_JAR="C:\Users\GEORGE PC\Downloads\DayGrid-Android\gradle\wrapper\gradle-wrapper.jar"

@rem Default JVM options
set DEFAULT_JVM_OPTS="-Xmx64m" "-Xms64m"

@rem Execute Gradle
%JAVA_EXE% %DEFAULT_JVM_OPTS% %JAVA_OPTS% %GRADLE_OPTS% "-Dorg.gradle.appname=gradlew" -classpath %WRAPPER_JAR% org.gradle.wrapper.GradleWrapperMain %*