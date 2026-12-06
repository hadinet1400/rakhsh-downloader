package app.rakhsh.downloader.engine

import java.io.IOException
import java.net.SocketTimeoutException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ErrorCodesTest {

    @Test
    fun `http status is preserved in the code`() {
        val code = ErrorCodes.from(IOException("HTTP 404"))
        assertEquals("HTTP_404", code)
        assertEquals("404", ErrorCodes.httpStatus(code))
    }

    @Test
    fun `plain network failures map to network`() {
        assertEquals(ErrorCodes.NETWORK, ErrorCodes.from(SocketTimeoutException("timeout")))
    }

    @Test
    fun `missing size is reported separately`() {
        assertEquals(
            ErrorCodes.NO_SIZE,
            ErrorCodes.from(IOException("The server did not report a file size")),
        )
    }

    @Test
    fun `ignored range support is reported separately`() {
        assertEquals(
            ErrorCodes.RANGE,
            ErrorCodes.from(IOException("The server ignored the range request")),
        )
    }

    @Test
    fun `dropped connection is reported as incomplete`() {
        assertEquals(
            ErrorCodes.INCOMPLETE,
            ErrorCodes.from(IOException("The connection dropped before the file was complete")),
        )
    }

    @Test
    fun `httpStatus ignores non http codes`() {
        assertNull(ErrorCodes.httpStatus(ErrorCodes.NETWORK))
        assertNull(ErrorCodes.httpStatus(null))
    }
}
