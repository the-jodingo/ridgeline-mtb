package com.joashcycles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.PrintWriter;
import java.io.StringWriter;
import org.junit.jupiter.api.Test;

class HealthServletTest {
    @Test
    void answers200WithTheStatusText() throws Exception {
        StringWriter body = new StringWriter();
        HttpServletResponse response = mock(HttpServletResponse.class);
        when(response.getWriter()).thenReturn(new PrintWriter(body));

        new HealthServlet().doGet(mock(HttpServletRequest.class), response);

        verify(response).setStatus(HttpServletResponse.SC_OK);
        assertEquals("RIDGELINE is running", body.toString().trim());
    }
}
