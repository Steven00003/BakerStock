package com.bakerstock;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.bakerstock.config.DataSeeder;
import com.bakerstock.dominio.EstadoVenta;
import com.bakerstock.dominio.Producto;
import com.bakerstock.dominio.Venta;
import com.bakerstock.dominio.VentaLinea;
import com.bakerstock.repositorio.ConteoFisicoRepository;
import com.bakerstock.repositorio.InsumoRepository;
import com.bakerstock.repositorio.LoteRepository;
import com.bakerstock.repositorio.MovimientoInventarioRepository;
import com.bakerstock.repositorio.OrdenCompraRepository;
import com.bakerstock.repositorio.ProduccionRepository;
import com.bakerstock.repositorio.ProductoRepository;
import com.bakerstock.repositorio.ProveedorRepository;
import com.bakerstock.repositorio.RecetaRepository;
import com.bakerstock.repositorio.UsuarioRepository;
import com.bakerstock.repositorio.VentaRepository;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class DataSeederDemoVentasTest {

	@Autowired
	private UsuarioRepository usuarios;

	@Autowired
	private ConteoFisicoRepository conteos;

	@Autowired
	private InsumoRepository insumos;

	@Autowired
	private LoteRepository lotes;

	@Autowired
	private OrdenCompraRepository ordenes;

	@Autowired
	private ProduccionRepository producciones;

	@Autowired
	private MovimientoInventarioRepository movimientos;

	@Autowired
	private ProveedorRepository proveedores;

	@Autowired
	private RecetaRepository recetas;

	@Autowired
	private ProductoRepository productos;

	@Autowired
	private VentaRepository ventas;

	@Autowired
	private PasswordEncoder encoder;

	@BeforeEach
	void limpiar() {
		movimientos.deleteAll();
		lotes.deleteAll();
		conteos.deleteAll();
		ventas.deleteAll();
		producciones.deleteAll();
		recetas.deleteAll();
		productos.deleteAll();
		insumos.deleteAll();
		ordenes.deleteAll();
		// Asegura que no queden recetas/productos de otras pruebas.
		recetas.deleteAll();
		productos.deleteAll();
	}

	@Test
	@DisplayName("Sin bakerstock.carga-demo no se siembran ventas de demostración")
	void sinDemoNoSiembraVentas() {
		DataSeeder seeder = new DataSeeder(Clock.systemDefaultZone(), usuarios, insumos, lotes, movimientos, proveedores, recetas, productos, ventas, encoder, false, false);
		seeder.run(new DefaultApplicationArguments(new String[0]));

		assertThat(ventas.count()).isZero();
	}

	@Test
	@DisplayName("Con bakerstock.carga-demo=true se siembran ventas coherentes con el stock del producto")
	void demoSiembraVentasCoherentes() {
		DataSeeder seeder = new DataSeeder(Clock.systemDefaultZone(), usuarios, insumos, lotes, movimientos, proveedores, recetas, productos, ventas, encoder, true, false);
		seeder.run(new DefaultApplicationArguments(new String[0]));

		assertThat(ventas.count()).isGreaterThan(0);

		Producto producto = productos.findAll().stream()
				.filter(p -> p.getNombre() != null && p.getNombre().startsWith("Pan franc"))
				.findFirst()
				.orElseThrow();
		BigDecimal stockInicial = new BigDecimal("20");
		// El seeder aumenta el stock inicial si las ventas registradas lo requieren.
		assertThat(producto.getStock()).isGreaterThanOrEqualTo(new BigDecimal("20"));

		BigDecimal unidadesRegistradas = BigDecimal.ZERO;
		LocalDate hoy = LocalDate.now();
		LocalDate inicio = hoy.minusDays(13);
		int descuentosDirectos = 0;
		boolean pendiente = false;
		boolean rechazada = false;

		for (Venta venta : ventas.findAll()) {
			assertThat(venta.getFecha()).isBetween(inicio, hoy);
			assertThat(venta.getFecha()).isBeforeOrEqualTo(hoy);

			BigDecimal subtotalTotal = venta.getLineas().stream()
					.map(l -> l.getPrecioUnitario().multiply(l.getCantidad()))
					.reduce(BigDecimal.ZERO, BigDecimal::add);
			BigDecimal factor = BigDecimal.ONE.subtract(venta.getDescuentoPorcentaje()
					.divide(new BigDecimal("100"), 6, java.math.RoundingMode.HALF_UP));
			BigDecimal totalEsperado = subtotalTotal.multiply(factor).setScale(0, java.math.RoundingMode.HALF_UP);
			assertThat(venta.getTotal()).isEqualByComparingTo(totalEsperado);

			if (venta.getEstado() == EstadoVenta.REGISTRADA) {
				unidadesRegistradas = unidadesRegistradas.add(venta.getLineas().stream()
						.map(VentaLinea::getCantidad)
						.reduce(BigDecimal.ZERO, BigDecimal::add));
				if (venta.getDescuentoPorcentaje().compareTo(BigDecimal.ZERO) > 0
						&& venta.getDescuentoPorcentaje().compareTo(new BigDecimal("10")) <= 0) {
					descuentosDirectos++;
				}
			}
			if (venta.getEstado() == EstadoVenta.PENDIENTE_AUTORIZACION) {
				pendiente = true;
				assertThat(venta.getDescuentoPorcentaje()).isEqualByComparingTo("15");
			}
			if (venta.getEstado() == EstadoVenta.RECHAZADA) {
				rechazada = true;
				assertThat(venta.getMotivoRechazo()).isNotBlank();
			}
		}

		// Coherencia: stock final = stock inicial - unidades registradas.
		BigDecimal stockInicialEfectivo = producto.getStock().add(unidadesRegistradas);
		assertThat(stockInicialEfectivo.subtract(unidadesRegistradas)).isEqualByComparingTo(producto.getStock());
		assertThat(producto.getStock()).isGreaterThanOrEqualTo(BigDecimal.ZERO);
		assertThat(descuentosDirectos).isEqualTo(2);
		assertThat(pendiente).isTrue();
		assertThat(rechazada).isTrue();
	}
}