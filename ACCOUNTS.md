# Accounts

Accounts, libraries, profiles and messages are stored in a Firebase project (Authentication and Firestore). Reading
together goes through its Realtime Database. The free plan is enough to start with.

## Setup

1. Create a project at https://console.firebase.google.com
2. Authentication: enable the Email/Password provider, and Google to offer "Continue with Google".
3. Firestore Database: create the database in production mode, then publish the contents of `firestore.rules`
   under Rules. These rules are what keep one account out of another's library.
4. Realtime Database, to read together: create it in locked mode, then publish the contents of `database.rules.json`
   under Rules.
5. Project settings: add a Web app and copy its `apiKey` and `projectId` into `firebase.properties` in the root of
   this repository, which git ignores:

   ```
   apiKey=...
   projectId=...
   googleClientId=...
   databaseUrl=https://...firebasedatabase.app
   ```

6. For Google, also add an Android app under Project settings, with the package name of the build (`app.manhwachan.dev` for
   debug builds) and the SHA-1 of the key it's signed with. `googleClientId` is the **web** client ID shown in the Google
   provider's settings. Builds with another package name or key can't sign in with Google until they are added too.

Without that file the app builds and works, but signing in is unavailable.

## Tests

With the Firebase CLI installed:

```
firebase emulators:exec --only auth,firestore,database --project demo-mihon "./gradlew :app:testDebugUnitTest --tests 'mihon.feature.*'"
```

Without the emulator, the tests that need it are skipped.

## Reports

What people report is kept in the `reports` collection, which only the owner of the project can read, in the Firebase
console. Nothing happens by itself when someone is reported: look at it regularly.
