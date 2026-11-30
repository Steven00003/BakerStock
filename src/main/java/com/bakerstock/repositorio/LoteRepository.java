package com.bakerstock.repositorio;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.bakerstock.dominio.Lote;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface LoteRepository extends JpaRepository<Lote, Long> {

	/**
	 * Lote más reciente de cada insumo (fecha de recepción y, en empate, mayor
	 * id) en una sola consulta. Precarga insumo y proveedor para evitar N+1.
	 */
	@EntityGraph(attributePaths = { "insumo", "proveedor" })
	@Query("""
			select l from Lote l
			where l.fechaRecepcion = (select max(l2.fechaRecepcion) from Lote l2 where l2.insumo = l.insumo)
			  and l.id = (select max(l3.id) from Lote l3
			              where l3.insumo = l.insumo and l3.fechaRecepcion = l.fechaRecepcion)
			""")
	List<Lote> findUltimosPorInsumo();

	boolean existsByInsumoId(Long insumoId);

	List<Lote> findByCantidadActualGreaterThanAndFechaVencimientoBefore(BigDecimal cantidad, LocalDate fecha);

	List<Lote> findByCantidadActualGreaterThanAndFechaVencimientoBetween(BigDecimal cantidad, LocalDate desde, LocalDate hasta);

	long countByCantidadActualGreaterThanAndFechaVencimientoBetween(BigDecimal cantidad, LocalDate desde, LocalDate hasta);

	long countByCantidadActualGreaterThanAndFechaVencimientoBefore(BigDecimal cantidad, LocalDate fecha);

	/** Conteo agregado por día de vencimiento para un mes (MEJ-09), sin N+1. */
	@Query("""
			select l.fechaVencimiento, count(l) from Lote l
			where l.cantidadActual > 0 and l.fechaVencimiento between :desde and :hasta
			group by l.fechaVencimiento
			order by l.fechaVencimiento
			""")
	List<Object[]> contarVencimientosPorDia(@Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta);

	/** Lotes vigentes de un día, precargando insumo y proveedor en una sola consulta. */
	@EntityGraph(attributePaths = { "insumo", "proveedor" })
	@Query("""
			select l from Lote l
			where l.cantidadActual > 0 and l.fechaVencimiento = :fecha
			order by l.insumo.nombre, l.numeroLote, l.id
			""")
	List<Lote> findVigentesPorFecha(@Param("fecha") LocalDate fecha);
}
