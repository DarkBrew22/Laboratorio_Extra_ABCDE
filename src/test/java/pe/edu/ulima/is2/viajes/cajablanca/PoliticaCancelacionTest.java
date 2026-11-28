package pe.edu.ulima.is2.viajes.cajablanca;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import pe.edu.ulima.is2.viajes.modelo.CategoriaCliente;
import pe.edu.ulima.is2.viajes.modelo.Cliente;
import pe.edu.ulima.is2.viajes.modelo.EstadoReserva;
import pe.edu.ulima.is2.viajes.modelo.PaqueteTuristico;
import pe.edu.ulima.is2.viajes.modelo.Reserva;
import pe.edu.ulima.is2.viajes.modelo.TipoDestino;
import pe.edu.ulima.is2.viajes.modelo.TipoDocumento;
import pe.edu.ulima.is2.viajes.servicio.PoliticaCancelacion;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PoliticaCancelacionTest {

    private static final LocalDate HOY = LocalDate.of(2026, 12, 1);

    private final PoliticaCancelacion politica = new PoliticaCancelacion();

    private Reserva reserva(EstadoReserva estado, boolean seguro, CategoriaCliente categoria, int diasAntes) {
        Cliente cliente = new Cliente(TipoDocumento.DNI, "12345678", "Ana Torres", "ana@correo.pe",
                LocalDate.of(1990, 5, 12), categoria);
        PaqueteTuristico paquete = new PaqueteTuristico("P-01", "Cusco", TipoDestino.NACIONAL,
                HOY.plusDays(diasAntes), 4, new BigDecimal("1000.00"), 10);
        Reserva reserva = new Reserva(cliente, paquete, 1, seguro, new BigDecimal("1000.00"), HOY.minusDays(60));
        if (estado != EstadoReserva.PENDIENTE) {
            reserva.confirmar("AUT1");
        }
        if (estado == EstadoReserva.CANCELADA) {
            reserva.cancelar();
        }
        return reserva;
    }

    @Test
    @DisplayName("CB01 - C1 (1-2-17): reserva no confirmada no recibe reembolso")
    void cb01NoConfirmada() {
        Reserva r = reserva(EstadoReserva.CANCELADA, false, CategoriaCliente.REGULAR, 20);
        assertEquals(0, politica.porcentajeReembolso(r, HOY));
    }

    @Test
    @DisplayName("CB02 - C2 (1-3-4-17): cancelación después de la salida")
    void cb02DespuesDeLaSalida() {
        Reserva r = reserva(EstadoReserva.CONFIRMADA, false, CategoriaCliente.REGULAR, -1);
        assertEquals(0, politica.porcentajeReembolso(r, HOY));
    }

    @Test
    @DisplayName("CB03 - C3 (1-3-5-6-17): con seguro de cancelación devuelve 100")
    void cb03ConSeguro() {
        Reserva r = reserva(EstadoReserva.CONFIRMADA, true, CategoriaCliente.REGULAR, 5);
        assertEquals(100, politica.porcentajeReembolso(r, HOY));
    }

    @Test
    @DisplayName("CB04 - C4 (1-3-5-7-8-17): 30 días antes devuelve 90")
    void cb04TreintaDias() {
        Reserva r = reserva(EstadoReserva.CONFIRMADA, false, CategoriaCliente.REGULAR, 30);
        assertEquals(90, politica.porcentajeReembolso(r, HOY));
    }

    @Test
    @DisplayName("CB05 - C5 (1-3-5-7-9-10-11-17): VIP con 15 días devuelve 75")
    void cb05VipQuinceDias() {
        Reserva r = reserva(EstadoReserva.CONFIRMADA, false, CategoriaCliente.VIP, 15);
        assertEquals(75, politica.porcentajeReembolso(r, HOY));
    }

    @Test
    @DisplayName("CB06 - C6 (1-3-5-7-9-10-12-17): no VIP con 20 días devuelve 50")
    void cb06NoVipVeinteDias() {
        Reserva r = reserva(EstadoReserva.CONFIRMADA, false, CategoriaCliente.FRECUENTE, 20);
        assertEquals(50, politica.porcentajeReembolso(r, HOY));
    }

    @Test
    @DisplayName("CB07 - C7 (1-3-5-7-9-13-14-15-17): frecuente con 7 días devuelve 25")
    void cb07FrecuenteSieteDias() {
        Reserva r = reserva(EstadoReserva.CONFIRMADA, false, CategoriaCliente.FRECUENTE, 7);
        assertEquals(25, politica.porcentajeReembolso(r, HOY));
    }

    @Test
    @DisplayName("CB08 - C8 (1-3-5-7-9-13-14-16-17): regular con 10 días no recibe reembolso")
    void cb08RegularDiezDias() {
        Reserva r = reserva(EstadoReserva.CONFIRMADA, false, CategoriaCliente.REGULAR, 10);
        assertEquals(0, politica.porcentajeReembolso(r, HOY));
    }

    @Test
    @DisplayName("CB09 - C9 (1-3-5-7-9-13-16-17): menos de 7 días no recibe reembolso")
    void cb09MenosDeSieteDias() {
        Reserva r = reserva(EstadoReserva.CONFIRMADA, false, CategoriaCliente.VIP, 6);
        assertEquals(0, politica.porcentajeReembolso(r, HOY));
    }

    @Test
    @DisplayName("CB10 - Límite: cancelar el mismo día de la salida con seguro devuelve 100")
    void cb10MismoDiaConSeguro() {
        Reserva r = reserva(EstadoReserva.CONFIRMADA, true, CategoriaCliente.REGULAR, 0);
        assertEquals(100, politica.porcentajeReembolso(r, HOY));
    }
}