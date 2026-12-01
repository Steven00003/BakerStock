package com.bakerstock;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.bakerstock.config.DataSeeder;
import com.bakerstock.dominio.Insumo;
import com.bakerstock.dominio.Lote;
import com.bakerstock.repositorio.InsumoRepository;
import com.bakerstock.repositorio.LoteRepository;
import com.bakerstock.repositorio.MovimientoInventarioRepository;
import com.bakerstock.repositorio.ProductoRepository;
import com.bakerstock.repositorio.ProveedorRepository;
import com.bakerstock.repositorio.VentaRepository;
import com.bakerstock.repositorio.RecetaRepository;
import com.bakerstock.repositorio.UsuarioRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * REQ-DESC-023: el cargador de datos de desarrollo siembra lotes de ejemplo
 * (con un lote vencido y uno próximo a vencer) para poder verificar el detalle
 * FEFO. Prueba unitaria sin base: solo repositorios simulados.
 */
class DatosDevTest {

	private final PasswordEncoder encoder = new BCryptPasswordEncoder();

	private UsuarioRepository usuariosVacios() {
		UsuarioRepository usuarios = mock(UsuarioRepository.class);
		when(usuarios.count()).thenReturn(0L);
		return usuarios;
	}

	@Test
	@DisplayName("REQ-DESC-023.3 el seeder siembra 8 insumos, 6 lotes de ejemplo y 3 proveedores, con vencidos y próximos a vencer")
	void siembraLotesDeEjemplo() {		InsumoRepository insumos = mock(InsumoRepository.class);
		when(insumos.count()).thenReturn(0L);
		when(insumos.save(any(Insumo.class))).thenAnswer(invocacion -> invocacion.getArgument(0, Insumo.class));

		LoteRepository lotes = mock(LoteRepository.class);
		when(lotes.count()).thenReturn(0L);
		when(lotes.save(any(Lote.class))).thenAnswer(invocacion -> invocacion.getArgument(0, Lote.class));

		ProveedorRepository proveedores = mock(ProveedorRepository.class);
		when(proveedores.count()).thenReturn(0L);

		new DataSeeder(Clock.systemDefaultZone(), usuariosVacios(), insumos, lotes, mock(MovimientoInventarioRepository.class), proveedores, mock(RecetaRepository.class), mock(ProductoRepository.class), mock(VentaRepository.class), encoder, false, false)
				.run(new DefaultApplicationArguments(new String[0]));

		ArgumentCaptor<Lote> lotesCapturados = ArgumentCaptor.forClass(Lote.class);
		verify(lotes, times(6)).save(lotesCapturados.capture());
		verify(insumos, times(8)).save(any(Insumo.class));
		verify(proveedores, times(3)).save(any());

		LocalDate hoy = LocalDate.now();
		assertThat(lotesCapturados.getAllValues()).anySatisfy(lote ->
				assertThat(lote.getFechaVencimiento()).isBefore(hoy));
		assertThat(lotesCapturados.getAllValues()).anySatisfy(lote -> {
			long dias = lote.getFechaVencimiento().toEpochDay() - hoy.toEpochDay();
			assertThat(dias).isBetween(0L, 15L);
		});
		assertThat(lotesCapturados.getAllValues()).allSatisfy(lote -> {
			assertThat(lote.getCantidadActual()).isPositive();
			assertThat(lote.getCostoUnitario()).isPositive();
		});
	}

	@Test
	@DisplayName("REQ-DESC-023.4 si la base ya tiene proveedores o insumos, el seeder no siembra de nuevo")
	void noDuplicaDatos() {
		InsumoRepository insumos = mock(InsumoRepository.class);
		when(insumos.count()).thenReturn(8L);

		LoteRepository lotes = mock(LoteRepository.class);
		when(lotes.count()).thenReturn(6L);

		ProveedorRepository proveedores = mock(ProveedorRepository.class);
		when(proveedores.count()).thenReturn(3L);

		new DataSeeder(Clock.systemDefaultZone(), usuariosVacios(), insumos, lotes, mock(MovimientoInventarioRepository.class), proveedores, mock(RecetaRepository.class), mock(ProductoRepository.class), mock(VentaRepository.class), encoder, false, false)
				.run(new DefaultApplicationArguments(new String[0]));

		verify(insumos, never()).save(any(Insumo.class));
		verify(lotes, never()).save(any(Lote.class));
		verify(proveedores, never()).save(any());
	}

	@Test
	@DisplayName("REQ-DESC-023.5 con carga-volumen=true el seeder alcanza 50 insumos y 200 lotes")
	void cargaVolumenCompleta() {
		AtomicInteger insumosGuardados = new AtomicInteger();
		InsumoRepository insumos = mock(InsumoRepository.class);
		when(insumos.count()).thenAnswer(invocacion -> (long) insumosGuardados.get());
		when(insumos.save(any(Insumo.class))).thenAnswer(invocacion -> {
			insumosGuardados.incrementAndGet();
			return invocacion.getArgument(0, Insumo.class);
		});
		when(insumos.saveAll(any())).thenAnswer(invocacion -> {
			@SuppressWarnings("unchecked")
			List<Insumo> nuevas = (List<Insumo>) invocacion.getArgument(0);
			insumosGuardados.addAndGet(nuevas.size());
			return nuevas;
		});

		AtomicInteger lotesGuardados = new AtomicInteger();
		LoteRepository lotes = mock(LoteRepository.class);
		when(lotes.count()).thenAnswer(invocacion -> (long) lotesGuardados.get());
		when(lotes.save(any(Lote.class))).thenAnswer(invocacion -> {
			lotesGuardados.incrementAndGet();
			return invocacion.getArgument(0, Lote.class);
		});
		when(lotes.saveAll(any())).thenAnswer(invocacion -> {
			@SuppressWarnings("unchecked")
			List<Lote> nuevas = (List<Lote>) invocacion.getArgument(0);
			lotesGuardados.addAndGet(nuevas.size());
			return nuevas;
		});

		ProveedorRepository proveedores = mock(ProveedorRepository.class);
		when(proveedores.count()).thenReturn(0L);

		new DataSeeder(Clock.systemDefaultZone(), usuariosVacios(), insumos, lotes, mock(MovimientoInventarioRepository.class), proveedores, mock(RecetaRepository.class), mock(ProductoRepository.class), mock(VentaRepository.class), encoder, false, true)
				.run(new DefaultApplicationArguments(new String[0]));

		assertThat(insumosGuardados.get()).isEqualTo(50);
		assertThat(lotesGuardados.get()).isEqualTo(200);
	}


	@Test
	@DisplayName("REQ-DESC-023.6 con carga-demo=true y carga-volumen=false no se crean insumos ni lotes de relleno")
	void cargaDemoNoCreaRelleno() {
		AtomicInteger insumosGuardados = new AtomicInteger();
		InsumoRepository insumos = mock(InsumoRepository.class);
		when(insumos.count()).thenAnswer(invocacion -> (long) insumosGuardados.get());
		when(insumos.save(any(Insumo.class))).thenAnswer(invocacion -> {
			insumosGuardados.incrementAndGet();
			return invocacion.getArgument(0, Insumo.class);
		});
		when(insumos.saveAll(any())).thenAnswer(invocacion -> {
			@SuppressWarnings("unchecked")
			List<Insumo> nuevas = (List<Insumo>) invocacion.getArgument(0);
			insumosGuardados.addAndGet(nuevas.size());
			return nuevas;
		});

		AtomicInteger lotesGuardados = new AtomicInteger();
		LoteRepository lotes = mock(LoteRepository.class);
		when(lotes.count()).thenAnswer(invocacion -> (long) lotesGuardados.get());
		when(lotes.save(any(Lote.class))).thenAnswer(invocacion -> {
			lotesGuardados.incrementAndGet();
			return invocacion.getArgument(0, Lote.class);
		});
		when(lotes.saveAll(any())).thenAnswer(invocacion -> {
			@SuppressWarnings("unchecked")
			List<Lote> nuevas = (List<Lote>) invocacion.getArgument(0);
			lotesGuardados.addAndGet(nuevas.size());
			return nuevas;
		});

		ProveedorRepository proveedores = mock(ProveedorRepository.class);
		when(proveedores.count()).thenReturn(0L);

		ArgumentCaptor<Insumo> insumosCapturados = ArgumentCaptor.forClass(Insumo.class);
		ArgumentCaptor<Lote> lotesCapturados = ArgumentCaptor.forClass(Lote.class);

		new DataSeeder(Clock.systemDefaultZone(), usuariosVacios(), insumos, lotes, mock(MovimientoInventarioRepository.class), proveedores, mock(RecetaRepository.class), mock(ProductoRepository.class), mock(VentaRepository.class), encoder, true, false)
				.run(new DefaultApplicationArguments(new String[0]));

		verify(insumos, times(8)).save(insumosCapturados.capture());
		verify(lotes, times(6)).save(lotesCapturados.capture());

		assertThat(insumosCapturados.getAllValues()).noneSatisfy(insumo ->
				assertThat(insumo.getNombre()).contains("demostraci"));
		assertThat(lotesCapturados.getAllValues()).noneSatisfy(lote ->
				assertThat(lote.getNumeroLote()).contains("DEMO-"));
	}

}
