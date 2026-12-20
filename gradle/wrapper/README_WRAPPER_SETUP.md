# One-time setup needed before `./gradlew` or CI works

`gradle-wrapper.jar` is a compiled binary file — it can't be safely
generated as plain text here, so it isn't included in this ZIP.

To generate it (one time, with Gradle or Android Studio installed locally):

```
gradle wrapper --gradle-version 8.7
```

Or simply open the project in Android Studio once — it generates the
wrapper jar automatically on first sync. After that, `./gradlew` and the
GitHub Actions workflow (`.github/workflows/android.yml`) will both work
as-is; `gradle-wrapper.properties` here already pins the matching Gradle
version (8.7) so nothing else needs to change.
