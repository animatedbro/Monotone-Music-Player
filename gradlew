#!/bin/sh
# Gradle wrapper script (GitHub Actions uses gradle/actions/setup-gradle; for local runs ensure gradle 8.9 or Android Studio)
exec gradle "$@"
