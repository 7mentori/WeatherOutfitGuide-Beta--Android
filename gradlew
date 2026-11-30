#!/bin/sh
# Minimal launcher for the Gradle wrapper (written offline - see README "Gradle wrapper").
# It runs gradle/wrapper/gradle-wrapper.jar when present. That JAR is a binary that could not be produced in the
# environment this project was authored in, so create it once with a local Gradle:  gradle wrapper --gradle-version 8.14.8
APP_HOME=$(cd "$(dirname "$0")" && pwd -P)
JAR="$APP_HOME/gradle/wrapper/gradle-wrapper.jar"
if [ ! -f "$JAR" ]; then
  echo "gradle/wrapper/gradle-wrapper.jar is missing." >&2
  echo "Fix: install Gradle 8.14.x and run once:  gradle wrapper --gradle-version 8.14.8" >&2
  echo "(Android Studio can also open this project directly: it downloads Gradle from gradle-wrapper.properties.)" >&2
  exit 1
fi
if [ -n "$JAVA_HOME" ] && [ -x "$JAVA_HOME/bin/java" ]; then JAVACMD="$JAVA_HOME/bin/java"; else JAVACMD=java; fi
exec "$JAVACMD" -Xmx64m -Xms64m -Dorg.gradle.appname=gradlew -classpath "$JAR" org.gradle.wrapper.GradleWrapperMain "$@"
