package pe.edu.ulima.is2.viajes.mutacion;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import pe.edu.ulima.is2.viajes.modelo.CategoriaCliente;
import pe.edu.ulima.is2.viajes.modelo.PaqueteTuristico;
import pe.edu.ulima.is2.viajes.modelo.TipoDestino;
import pe.edu.ulima.is2.viajes.servicio.CalculadoraPrecio;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CalculadoraPrecioTest {

    private static final LocalDate TEMPORADA_BAJA = LocalDate.of(2027, 5, 10);

    private final CalculadoraPrecio calculadora = new CalculadoraPrecio();

    private PaqueteTuristico paquete(TipoDestino tipo, LocalDate salida) {
        return new PaqueteTuristico("P-01", "Destino", tipo, salida, 5, new BigDecimal("1000.00"), 30);
    }

    private BigDecimal calcular(int pasajeros, CategoriaCliente categoria) {
        return calculadora.calcular(paquete(TipoDestino.NACIONAL, TEMPORADA_BAJA), pasajeros, categoria, false);
    }

    @Test
    @DisplayName("P2 - Un pasajero regular en temporada baja paga el precio base")
    void unPasajeroRegular() {
        assertEquals(new BigDecimal("1000.00"), calcular(1, CategoriaCliente.REGULAR));
    }

    @ParameterizedTest(name = "P1 - {0} pasajeros no se permite")
    @ValueSource(ints = {0, 21})
    void pasajerosFueraDeRango(int pasajeros) {
        assertThrows(IllegalArgumentException.class, () -> calcular(pasajeros, CategoriaCliente.REGULAR));
    }

    @Test
    @DisplayName("P1, P4 - 20 pasajeros es el máximo permitido")
    void veintePasajeros() {
        assertEquals(new BigDecimal("18000.00"), calcular(20, CategoriaCliente.REGULAR));
    }

    @ParameterizedTest(name = "P3 - salida en el mes {0}: total {1}")
    @CsvSource({
            "12, 1150.00",
            "1, 1150.00",
            "2, 1150.00",
            "7, 1150.00",
            "3, 1000.00",
            "6, 1000.00",
            "8, 1000.00",
            "11, 1000.00"
    })
    void temporadaAlta(int mes, String esperado) {
        BigDecimal total = calculadora.calcular(paquete(TipoDestino.NACIONAL, LocalDate.of(2027, mes, 10)),
                1, CategoriaCliente.REGULAR, false);
        assertEquals(new BigDecimal(esperado), total);
    }

    @ParameterizedTest(name = "P4 - {0} pasajeros regulares: total {1}")
    @CsvSource({
            "3, 3000.00",
            "4, 3800.00",
            "7, 6650.00",
            "8, 7200.00"
    })
    void descuentoPorGrupo(int pasajeros, String esperado) {
        assertEquals(new BigDecimal(esperado), calcular(pasajeros, CategoriaCliente.REGULAR));
    }

    @ParameterizedTest(name = "P5 - un pasajero {0}: total {1}")
    @CsvSource({
            "FRECUENTE, 970.00",
            "VIP, 930.00"
    })
    void descuentoPorCategoria(CategoriaCliente categoria, String esperado) {
        assertEquals(new BigDecimal(esperado), calcular(1, categoria));
    }

    @Test
    @DisplayName("P6 - Grupo grande VIP: 10 % + 7 % = 17 % se limita a 15 %")
    void descuentoTopado() {
        assertEquals(new BigDecimal("6800.00"), calcular(8, CategoriaCliente.VIP));
    }

    @Test
    @DisplayName("P6 - Grupo grande frecuente: 10 % + 3 % = 13 % no llega al tope")
    void descuentoSumadoSinTope() {
        assertEquals(new BigDecimal("6960.00"), calcular(8, CategoriaCliente.FRECUENTE));
    }

    @ParameterizedTest(name = "P7 - seguro {0}: total {1}")
    @CsvSource({
            "NACIONAL, 2070.00",
            "INTERNACIONAL, 2120.00"
    })
    void seguroPorPasajero(TipoDestino tipo, String esperado) {
        BigDecimal total = calculadora.calcular(paquete(tipo, TEMPORADA_BAJA), 2, CategoriaCliente.REGULAR, true);
        assertEquals(new BigDecimal(esperado), total);
    }

    @Test
    @DisplayName("P6, P7 - El seguro se suma al final y no recibe descuento")
    void seguroSinDescuento() {
        BigDecimal total = calculadora.calcular(paquete(TipoDestino.NACIONAL, TEMPORADA_BAJA),
                4, CategoriaCliente.FRECUENTE, true);
        assertEquals(new BigDecimal("3820.00"), total);
    }

    @Test
    @DisplayName("P3-P8 - Temporada alta, grupo grande VIP, seguro internacional")
    void todasLasReglasJuntas() {
        BigDecimal total = calculadora.calcular(paquete(TipoDestino.INTERNACIONAL, LocalDate.of(2027, 12, 1)),
                10, CategoriaCliente.VIP, true);
        assertEquals(new BigDecimal("10375.00"), total);
    }
}
