package com.sporty.aviation.controller.advice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

import com.sporty.aviation.exception.AirportDataProviderUnavailableException;
import com.sporty.aviation.exception.AirportNotFoundException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.DefaultMessageSourceResolvable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler globalExceptionHandler = new GlobalExceptionHandler();

    @Test
    void shouldReturnBadRequestWithAllValidationMessages() {
        // given
        List<DefaultMessageSourceResolvable> errors = List.of(
                new DefaultMessageSourceResolvable(null, "ICAO code must be 4 letters or digits"),
                new DefaultMessageSourceResolvable(null, "another constraint failed"));
        HandlerMethodValidationException exception = mock(HandlerMethodValidationException.class);
        doReturn(errors).when(exception).getAllErrors();
        ServletWebRequest request = new ServletWebRequest(new MockHttpServletRequest(), new MockHttpServletResponse());

        // when
        ResponseEntity<Object> response = globalExceptionHandler.handleHandlerMethodValidationException(
                exception, new HttpHeaders(), HttpStatus.BAD_REQUEST, request);

        // then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isInstanceOf(ProblemDetail.class);
        ProblemDetail problem = (ProblemDetail) response.getBody();
        assertThat(problem.getDetail()).isEqualTo("ICAO code must be 4 letters or digits; another constraint failed");
    }

    @Test
    void shouldReturnNotFoundWhenAirportIsNotFound() {
        // given
        AirportNotFoundException exception = new AirportNotFoundException("ZZZZ");

        // when
        ProblemDetail problem = globalExceptionHandler.handleAirportNotFound(exception);

        // then
        assertThat(problem.getStatus()).isEqualTo(HttpStatus.NOT_FOUND.value());
        assertThat(problem.getDetail()).isEqualTo("Airport ZZZZ was not found");
    }

    @Test
    void shouldReturnServiceUnavailableWhenProviderIsUnavailable() {
        // given
        AirportDataProviderUnavailableException exception =
                new AirportDataProviderUnavailableException(new ResourceAccessException("I/O error"));

        // when
        ProblemDetail problem = globalExceptionHandler.handleAirportDataProviderUnavailable(exception);

        // then
        assertThat(problem.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE.value());
        assertThat(problem.getDetail()).isEqualTo("Airport data provider is temporarily unavailable");
    }

    @Test
    void shouldReturnBadGatewayWhenUpstreamRejectsRequest() {
        // given
        HttpClientErrorException exception = new HttpClientErrorException(HttpStatus.BAD_REQUEST);

        // when
        ProblemDetail problem = globalExceptionHandler.handleUpstreamRejectedRequest(exception);

        // then
        assertThat(problem.getStatus()).isEqualTo(HttpStatus.BAD_GATEWAY.value());
        assertThat(problem.getDetail()).isEqualTo("Upstream service rejected the request");
    }

    @Test
    void shouldReturnGenericInternalServerErrorWithoutLeakingExceptionMessage() {
        // given
        IllegalStateException exception = new IllegalStateException("database password is wrong");

        // when
        ProblemDetail problem = globalExceptionHandler.handleUnexpected(exception);

        // then
        assertThat(problem.getStatus()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR.value());
        assertThat(problem.getDetail()).isEqualTo("Unexpected error").doesNotContain("password");
    }
}
