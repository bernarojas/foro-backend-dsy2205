#set( $symbol_dollar = '$' )
package ${package}.exception;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/** Cada tipo de error sale como JSON con la misma forma y el código HTTP que corresponde. */
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();
    private final MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/ejemplo");

    @Test
    void lasExcepcionesDeNegocioLlevanSuCodigo() {
        assertThat(ApiException.noEncontrado("x").getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(ApiException.conflicto("x").getStatus()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(ApiException.noAutenticado("x").getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(ApiException.prohibido("x").getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(ApiException.solicitudInvalida("x").getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);

        ResponseEntity<ErrorResponse> r = handler.negocio(ApiException.conflicto("Ya existe"), req);

        assertThat(r.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(r.getBody().mensaje()).isEqualTo("Ya existe");
        assertThat(r.getBody().ruta()).isEqualTo("/api/ejemplo");
        assertThat(r.getBody().campos()).isNull();
    }

    @Test
    void laValidacionDevuelveElPrimerErrorDeCadaCampo() throws Exception {
        BeanPropertyBindingResult errores = new BeanPropertyBindingResult(new Object(), "solicitud");
        errores.rejectValue(null, "x");
        errores.addError(new org.springframework.validation.FieldError("solicitud", "nombre", "Es obligatorio"));
        errores.addError(new org.springframework.validation.FieldError("solicitud", "nombre", "Muy corto"));
        MethodArgumentNotValidException ex = new MethodArgumentNotValidException(parametro(), errores);

        ResponseEntity<ErrorResponse> r = handler.validacion(ex, req);

        assertThat(r.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(r.getBody().campos()).containsEntry("nombre", "Es obligatorio").hasSize(1);
    }

    @Test
    void otrosErroresDeLaSolicitud() throws Exception {
        assertThat(handler.jsonInvalido(null, req).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);

        MethodArgumentTypeMismatchException tipo =
                new MethodArgumentTypeMismatchException("abc", Long.class, "id", parametro(), null);
        assertThat(handler.tipoInvalido(tipo, req).getBody().mensaje())
                .isEqualTo("El parámetro \"id\" tiene un valor no válido");
    }

    @Test
    void erroresDeLaBaseYErroresInesperados() {
        DataIntegrityViolationException integridad =
                new DataIntegrityViolationException("FK", new RuntimeException("ORA-02292"));

        assertThat(handler.integridad(integridad, req).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(handler.inesperado(new IllegalStateException("detalle"), req).getBody().mensaje())
                .isEqualTo("Ocurrió un error inesperado");
    }

    @SuppressWarnings("unused")
    private void metodo(Long id) {
    }

    private static MethodParameter parametro() throws NoSuchMethodException {
        return new MethodParameter(GlobalExceptionHandlerTest.class.getDeclaredMethod("metodo", Long.class), 0);
    }
}
