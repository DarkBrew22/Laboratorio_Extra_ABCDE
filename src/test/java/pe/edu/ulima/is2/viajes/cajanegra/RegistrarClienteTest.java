package pe.edu.ulima.is2.viajes.cajanegra;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import pe.edu.ulima.is2.viajes.modelo.CategoriaCliente;
import pe.edu.ulima.is2.viajes.modelo.Cliente;
import pe.edu.ulima.is2.viajes.modelo.TipoDocumento;
import pe.edu.ulima.is2.viajes.repositorio.ClienteRepositoryEnMemoria;
import pe.edu.ulima.is2.viajes.servicio.RegistroClienteService;
import pe.edu.ulima.is2.viajes.servicio.ValidacionException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RegistrarClienteTest {

    private ClienteRepositoryEnMemoria repositorio;
    private RegistroClienteService service;

    @BeforeEach
    void setUp() {
        Clock reloj = Clock.fixed(Instant.parse("2026-11-27T15:00:00Z"), ZoneId.of("America/Lima"));
        repositorio = new ClienteRepositoryEnMemoria();
        service = new RegistroClienteService(repositorio, reloj);
    }

    @Test
    @DisplayName("CN01 - DNI válido con todos los datos correctos")
    void cn01DniValido() {
        Cliente c = service.registrar("DNI", "12345678", "Ana Torres", "ana@correo.pe", "1990-05-12");
        assertEquals(TipoDocumento.DNI, c.getTipoDocumento());
        assertEquals("12345678", c.getNumeroDocumento());
        assertEquals(CategoriaCliente.REGULAR, c.getCategoria());
        assertEquals(1, repositorio.listar().size());
    }

    @Test
    @DisplayName("CN02 - Pasaporte en minúsculas con espacios, tildes y titular que cumple 18 hoy")
    void cn02PasaporteValido() {
        Cliente c = service.registrar("pasaporte", " ab12cd34 ", "José Muñoz Güemes",
                "Jose@Correo.COM.pe", "2008-11-27");
        assertEquals(TipoDocumento.PASAPORTE, c.getTipoDocumento());
        assertEquals("AB12CD34", c.getNumeroDocumento());
        assertEquals("jose@correo.com.pe", c.getEmail());
        assertEquals(LocalDate.of(2008, 11, 27), c.getFechaNacimiento());
    }

    @ParameterizedTest(name = "{0}")
    @DisplayName("CN03-CN04 - Valores límite válidos de pasaporte y nombres")
    @CsvSource({
            "CN03 límite inferior, AB1234, Al",
            "CN04 límite superior, ABCDEF123456, AbcdefghijAbcdefghijAbcdefghijAbcdefghijAbcdefghijAbcdefghij"
    })
    void limitesValidos(String id, String pasaporte, String nombres) {
        Cliente c = service.registrar("PASAPORTE", pasaporte, nombres, "al@correo.pe", "1990-05-12");
        assertEquals(nombres, c.getNombres());
    }

    @ParameterizedTest(name = "{0} - campo {6}")
    @DisplayName("CN05-CN24 - Cada caso inválido rompe un solo dato")
    @CsvSource({
            "CN05, '', 12345678, Ana Torres, ana@correo.pe, 1990-05-12, tipoDocumento",
            "CN06, CE, 12345678, Ana Torres, ana@correo.pe, 1990-05-12, tipoDocumento",
            "CN07, DNI, '', Ana Torres, ana@correo.pe, 1990-05-12, numeroDocumento",
            "CN08, DNI, 1234567, Ana Torres, ana@correo.pe, 1990-05-12, numeroDocumento",
            "CN09, DNI, 123456789, Ana Torres, ana@correo.pe, 1990-05-12, numeroDocumento",
            "CN10, DNI, 1234567A, Ana Torres, ana@correo.pe, 1990-05-12, numeroDocumento",
            "CN11, PASAPORTE, AB123, Ana Torres, ana@correo.pe, 1990-05-12, numeroDocumento",
            "CN12, PASAPORTE, AB1234567890C, Ana Torres, ana@correo.pe, 1990-05-12, numeroDocumento",
            "CN13, PASAPORTE, AB-1234, Ana Torres, ana@correo.pe, 1990-05-12, numeroDocumento",
            "CN14, DNI, 12345678, '', ana@correo.pe, 1990-05-12, nombres",
            "CN15, DNI, 12345678, A, ana@correo.pe, 1990-05-12, nombres",
            "CN16, DNI, 12345678, AbcdefghijAbcdefghijAbcdefghijAbcdefghijAbcdefghijAbcdefghijk, ana@correo.pe, 1990-05-12, nombres",
            "CN17, DNI, 12345678, Ana3, ana@correo.pe, 1990-05-12, nombres",
            "CN18, DNI, 12345678, Ana Torres, '', 1990-05-12, email",
            "CN19, DNI, 12345678, Ana Torres, anacorreo.pe, 1990-05-12, email",
            "CN20, DNI, 12345678, Ana Torres, ana@correo, 1990-05-12, email",
            "CN21, DNI, 12345678, Ana Torres, ana@correo.pe, '', fechaNacimiento",
            "CN22, DNI, 12345678, Ana Torres, ana@correo.pe, 12/05/1990, fechaNacimiento",
            "CN23, DNI, 12345678, Ana Torres, ana@correo.pe, 2001-02-30, fechaNacimiento",
            "CN24, DNI, 12345678, Ana Torres, ana@correo.pe, 2008-11-28, fechaNacimiento"
    })
    void casosInvalidos(String id, String tipo, String numero, String nombres, String email,
                        String fecha, String campoEsperado) {
        ValidacionException e = assertThrows(ValidacionException.class,
                () -> service.registrar(tipo, numero, nombres, email, fecha));
        assertEquals(campoEsperado, e.getCampo());
        assertTrue(repositorio.listar().isEmpty());
    }

    @Test
    @DisplayName("CN25 - NV10: DNI ya registrado")
    void cn25DniRepetido() {
        service.registrar("DNI", "12345678", "Ana Torres", "ana@correo.pe", "1990-05-12");
        ValidacionException e = assertThrows(ValidacionException.class,
                () -> service.registrar("DNI", "12345678", "Luis Pérez", "luis@correo.pe", "1985-03-02"));
        assertEquals("numeroDocumento", e.getCampo());
        assertEquals(1, repositorio.listar().size());
    }

    @Test
    @Tag("defecto")
    @DisplayName("CN26 - NV11 (DEF-01): pasaporte repetido escrito en minúsculas")
    void cn26PasaporteRepetidoMinusculas() {
        service.registrar("PASAPORTE", "AB123456", "Ana Torres", "ana@correo.pe", "1990-05-12");
        ValidacionException e = assertThrows(ValidacionException.class,
                () -> service.registrar("PASAPORTE", "ab123456", "Luis Pérez", "luis@correo.pe", "1985-03-02"));
        assertEquals("numeroDocumento", e.getCampo());
        assertEquals(1, repositorio.listar().size());
    }
}