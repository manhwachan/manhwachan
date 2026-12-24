package mihon.feature.sync.cloud

import java.io.IOException

sealed class CloudException(message: String) : IOException(message) {

    /** The server refused the credentials. [code] is the reason it gave, such as `EMAIL_EXISTS`. */
    class Auth(val code: String) : CloudException(code)

    /** Someone is not signed in, or their session has ended and they have to sign in again. */
    class SignedOut : CloudException("Signed out")

    /** A document changed since it was last read, so it has to be read again before it's written. */
    class Conflict : CloudException("Conflict")

    class Http(val status: Int, message: String) : CloudException("HTTP $status: $message")
}
