package pe.edu.ulima.is2.viajes.mocks;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pe.edu.ulima.is2.viajes.integracion.Notificador;
import pe.edu.ulima.is2.viajes.integracion.PasarelaPago;
import pe.edu.ulima.is2.viajes.integracion.ResultadoPago;
import pe.edu.ulima.is2.viajes.modelo.CategoriaCliente;
import pe.edu.ulima.is2.viajes.modelo.Cliente;
import pe.edu.ulima.is2.viajes.modelo.EstadoReserva;
import pe.edu.ulima.is2.viajes.modelo.PaqueteTuristico;
import pe.edu.ulima.is2.viajes.modelo.Reserva;
import pe.edu.ulima.is2.viajes.modelo.TipoDestino;
import pe.edu.ulima.is2.viajes.modelo.TipoDocumento;
import pe.edu.ulima.is2.viajes.repositorio.ClienteRepository;
import pe.edu.ulima.is2.viajes.repositorio.PaqueteRepository;
import pe.edu.ulima.is2.viajes.repositorio.ReservaRepository;
import pe.edu.ulima.is2.viajes.servicio.CalculadoraPrecio;
import pe.edu.ulima.is2.viajes.servicio.PagoRechazadoException;
import pe.edu.ulima.is2.viajes.servicio.PoliticaCancelacion;
import pe.edu.ulima.is2.viajes.servicio.ReservaException;
import pe.edu.ulima.is2.viajes.servicio.ReservaService;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

/**
 * Pruebas unitarias de ReservaService aislando TODAS sus dependencias con stubs de Mockito (Parte C).
 * El caso MK01 es un ejemplo resuelto: úselo como modelo para el resto.
 *
 * Solo se programan respuestas (when/thenReturn, thenAnswer, thenThrow, doThrow) y se verifica el
 * RESULTADO observable: valor devuelto, excepción lanzada y estado de los objetos.
 */
@ExtendWith(MockitoExtension.class)
class ReservaServiceTest {

    private static final LocalDate HOY = LocalDate.of(2026, 11, 27);

    @Mock private ClienteRepository clienteRepository;
    @Mock private PaqueteRepository paqueteRepository;
    @Mock private ReservaRepository reservaRepository;
    @Mock private CalculadoraPrecio calculadoraPrecio;
    @Mock private PoliticaCancelacion politicaCancelacion;
    @Mock private PasarelaPago pasarelaPago;
    @Mock private Notificador notificador;

    private ReservaService service;
    private Cliente cliente;
    private PaqueteTuristico paquete;

    @BeforeEach
    void setUp() {
        Clock reloj = Clock.fixed(HOY.atStartOfDay(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault());
        service = new ReservaService(clienteRepository, paqueteRepository, reservaRepository, calculadoraPrecio,
                politicaCancelacion, pasarelaPago, notificador, reloj);
        cliente = new Cliente(TipoDocumento.DNI, "45678912", "Ana Torres", "ana@correo.pe",
                LocalDate.of(1990, 5, 12), CategoriaCliente.FRECUENTE);
        paquete = new PaqueteTuristico("CUS-01", "Cusco", TipoDestino.NACIONAL, HOY.plusDays(40), 4,
                new BigDecimal("1450.00"), 10);
    }

    @Test
    @DisplayName("MK01 - Reserva exitosa: cobra el monto calculado, confirma la reserva y notifica")
    void reservaExitosa() {
        // Arrange: se programa (stubbing) la respuesta de cada dependencia
        when(clienteRepository.buscarPorDocumento(TipoDocumento.DNI, "45678912")).thenReturn(Optional.of(cliente));
        when(paqueteRepository.buscarPorCodigo("CUS-01")).thenReturn(Optional.of(paquete));
        when(calculadoraPrecio.calcular(paquete, 2, CategoriaCliente.FRECUENTE, false))
                .thenReturn(new BigDecimal("2813.00"));
        when(pasarelaPago.cobrar("4111111111111111", new BigDecimal("2813.00")))
                .thenReturn(ResultadoPago.aprobado("AUT123"));
        when(reservaRepository.guardar(any(Reserva.class))).thenAnswer(inv -> {
            Reserva guardada = inv.getArgument(0);   // el stub simula que la BD asigna el id
            guardada.setId(1L);
            return guardada;
        });

        // Act
        Reserva reserva = service.reservar(TipoDocumento.DNI, "45678912", "CUS-01", 2, false, "4111111111111111");

        // Assert: resultado y estado observable
        assertEquals(1L, reserva.getId());                       // pasó por reservaRepository.guardar
        assertEquals(EstadoReserva.CONFIRMADA, reserva.getEstado());
        assertEquals("AUT123", reserva.getCodigoAutorizacion());  // viene del stub de la pasarela
        assertEquals(new BigDecimal("2813.00"), reserva.getMontoTotal());
        assertEquals(HOY, reserva.getFechaReserva());             // viene del reloj fijo
        assertEquals(8, paquete.getCuposDisponibles());           // 10 - 2 pasajeros
    }

    private Reserva reservaConfirmada(String monto) {
        Reserva reserva = new Reserva(cliente, paquete, 2, false, new BigDecimal(monto), HOY.minusDays(10));
        reserva.confirmar("AUT123");
        reserva.setId(7L);
        return reserva;
    }

    private void programarReservaExitosa() {
        when(clienteRepository.buscarPorDocumento(TipoDocumento.DNI, "45678912")).thenReturn(Optional.of(cliente));
        when(paqueteRepository.buscarPorCodigo("CUS-01")).thenReturn(Optional.of(paquete));
        when(calculadoraPrecio.calcular(paquete, 2, CategoriaCliente.FRECUENTE, false))
                .thenReturn(new BigDecimal("2813.00"));
        when(pasarelaPago.cobrar("4111111111111111", new BigDecimal("2813.00")))
                .thenReturn(ResultadoPago.aprobado("AUT123"));
        when(reservaRepository.guardar(any(Reserva.class))).thenAnswer(inv -> {
            Reserva guardada = inv.getArgument(0);
            guardada.setId(1L);
            return guardada;
        });
    }

    @Test
    @DisplayName("MK02 - RN1: cliente no registrado")
    void clienteNoRegistrado() {
        when(clienteRepository.buscarPorDocumento(TipoDocumento.DNI, "00000000")).thenReturn(Optional.empty());

        assertThrows(ReservaException.class,
                () -> service.reservar(TipoDocumento.DNI, "00000000", "CUS-01", 2, false, "4111111111111111"));
    }

    @Test
    @DisplayName("MK03 - RN2: paquete inexistente")
    void paqueteInexistente() {
        when(clienteRepository.buscarPorDocumento(TipoDocumento.DNI, "45678912")).thenReturn(Optional.of(cliente));
        when(paqueteRepository.buscarPorCodigo("XXX-99")).thenReturn(Optional.empty());

        assertThrows(ReservaException.class,
                () -> service.reservar(TipoDocumento.DNI, "45678912", "XXX-99", 2, false, "4111111111111111"));
    }

    @Test
    @DisplayName("MK04 - RN3: el paquete sale hoy, ya no admite reservas")
    void paqueteSaleHoy() {
        PaqueteTuristico saleHoy = new PaqueteTuristico("LIM-02", "Paracas", TipoDestino.NACIONAL, HOY, 2,
                new BigDecimal("600.00"), 10);
        when(clienteRepository.buscarPorDocumento(TipoDocumento.DNI, "45678912")).thenReturn(Optional.of(cliente));
        when(paqueteRepository.buscarPorCodigo("LIM-02")).thenReturn(Optional.of(saleHoy));

        assertThrows(ReservaException.class,
                () -> service.reservar(TipoDocumento.DNI, "45678912", "LIM-02", 2, false, "4111111111111111"));
        assertEquals(10, saleHoy.getCuposDisponibles());
    }

    @Test
    @DisplayName("MK05 - RN4: no hay cupos suficientes y no se intenta cobrar")
    void sinCuposSuficientes() {
        when(clienteRepository.buscarPorDocumento(TipoDocumento.DNI, "45678912")).thenReturn(Optional.of(cliente));
        when(paqueteRepository.buscarPorCodigo("CUS-01")).thenReturn(Optional.of(paquete));

        assertThrows(ReservaException.class,
                () -> service.reservar(TipoDocumento.DNI, "45678912", "CUS-01", 11, false, "4111111111111111"));
        assertEquals(10, paquete.getCuposDisponibles());
    }

    @Test
    @DisplayName("MK06 - RN5, RN6: la pasarela rechaza el cobro")
    void pagoRechazado() {
        when(clienteRepository.buscarPorDocumento(TipoDocumento.DNI, "45678912")).thenReturn(Optional.of(cliente));
        when(paqueteRepository.buscarPorCodigo("CUS-01")).thenReturn(Optional.of(paquete));
        when(calculadoraPrecio.calcular(any(PaqueteTuristico.class), anyInt(), any(CategoriaCliente.class), eq(false)))
                .thenReturn(new BigDecimal("2813.00"));
        when(pasarelaPago.cobrar(anyString(), eq(new BigDecimal("2813.00"))))
                .thenReturn(ResultadoPago.rechazado("Fondos insuficientes"));

        PagoRechazadoException e = assertThrows(PagoRechazadoException.class,
                () -> service.reservar(TipoDocumento.DNI, "45678912", "CUS-01", 2, false, "4111111111111111"));
        assertTrue(e.getMessage().contains("Fondos insuficientes"));
        assertEquals(10, paquete.getCuposDisponibles());
    }

    @Test
    @DisplayName("MK07 - RN7, RN8: falla la notificación pero la reserva se devuelve confirmada")
    void fallaNotificacionAlReservar() {
        programarReservaExitosa();
        doThrow(new RuntimeException("Servidor de correo caído")).when(notificador).enviarConfirmacion(any(Reserva.class));

        Reserva reserva = service.reservar(TipoDocumento.DNI, "45678912", "CUS-01", 2, false, "4111111111111111");

        assertEquals(1L, reserva.getId());
        assertEquals(EstadoReserva.CONFIRMADA, reserva.getEstado());
        assertEquals(8, paquete.getCuposDisponibles());
    }

    @Test
    @DisplayName("MK08 - RN9: la reserva no existe")
    void cancelarReservaInexistente() {
        when(reservaRepository.buscarPorId(99L)).thenReturn(Optional.empty());

        assertThrows(ReservaException.class, () -> service.cancelar(99L));
    }

    @Test
    @DisplayName("MK09 - RN9: la reserva ya está cancelada")
    void cancelarReservaYaCancelada() {
        Reserva reserva = reservaConfirmada("2813.00");
        reserva.cancelar();
        when(reservaRepository.buscarPorId(7L)).thenReturn(Optional.of(reserva));

        assertThrows(ReservaException.class, () -> service.cancelar(7L));
    }

    @Test
    @DisplayName("MK10 - RN10, RN11, RN13: reembolso del 25 % redondeado a 2 decimales")
    void cancelarConReembolso() {
        Reserva reserva = reservaConfirmada("2813.15");
        when(reservaRepository.buscarPorId(7L)).thenReturn(Optional.of(reserva));
        when(politicaCancelacion.porcentajeReembolso(reserva, HOY)).thenReturn(25);
        when(pasarelaPago.reembolsar("AUT123", new BigDecimal("703.29"))).thenReturn(ResultadoPago.aprobado("R-AUT123"));

        BigDecimal reembolso = service.cancelar(7L);

        assertEquals(new BigDecimal("703.29"), reembolso);
        assertEquals(EstadoReserva.CANCELADA, reserva.getEstado());
        assertEquals(12, paquete.getCuposDisponibles());
    }

    @Test
    @Tag("defecto")
    @DisplayName("MK11 - RN11, RN13 (DEF-02): reembolso cero no recurre a la pasarela")
    void cancelarSinReembolsoNoUsaPasarela() {
        Reserva reserva = reservaConfirmada("2813.00");
        when(reservaRepository.buscarPorId(7L)).thenReturn(Optional.of(reserva));
        when(politicaCancelacion.porcentajeReembolso(any(Reserva.class), eq(HOY))).thenReturn(0);
        lenient().when(pasarelaPago.reembolsar(anyString(), any(BigDecimal.class)))
                .thenThrow(new IllegalStateException("Pasarela no disponible"));

        BigDecimal reembolso = service.cancelar(7L);

        assertEquals(new BigDecimal("0.00"), reembolso);
        assertEquals(EstadoReserva.CANCELADA, reserva.getEstado());
        assertEquals(12, paquete.getCuposDisponibles());
    }

    @Test
    @DisplayName("MK12 - RN12: la pasarela rechaza el reembolso")
    void reembolsoRechazado() {
        Reserva reserva = reservaConfirmada("2813.00");
        when(reservaRepository.buscarPorId(7L)).thenReturn(Optional.of(reserva));
        when(politicaCancelacion.porcentajeReembolso(reserva, HOY)).thenReturn(90);
        when(pasarelaPago.reembolsar(eq("AUT123"), any(BigDecimal.class)))
                .thenReturn(ResultadoPago.rechazado("Operación no permitida"));

        assertThrows(PagoRechazadoException.class, () -> service.cancelar(7L));
        assertEquals(EstadoReserva.CONFIRMADA, reserva.getEstado());
        assertEquals(10, paquete.getCuposDisponibles());
    }

    @Test
    @DisplayName("MK13 - RN13: falla la notificación de cancelación pero se devuelve el reembolso")
    void fallaNotificacionAlCancelar() {
        Reserva reserva = reservaConfirmada("2813.00");
        when(reservaRepository.buscarPorId(7L)).thenReturn(Optional.of(reserva));
        when(politicaCancelacion.porcentajeReembolso(reserva, HOY)).thenReturn(50);
        when(pasarelaPago.reembolsar("AUT123", new BigDecimal("1406.50"))).thenReturn(ResultadoPago.aprobado("R-AUT123"));
        doThrow(new RuntimeException("Servidor de correo caído"))
                .when(notificador).enviarCancelacion(any(Reserva.class), any(BigDecimal.class));

        BigDecimal reembolso = service.cancelar(7L);

        assertEquals(new BigDecimal("1406.50"), reembolso);
        assertEquals(EstadoReserva.CANCELADA, reserva.getEstado());
    }
}
