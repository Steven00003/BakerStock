package com.bakerstock.repositorio;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.bakerstock.dominio.EstadoVenta;
import com.bakerstock.dominio.Usuario;
import com.bakerstock.dominio.Venta;

public interface VentaRepository extends JpaRepository<Venta, Long> {

	@EntityGraph(attributePaths = {"cajero", "lineas", "lineas.producto"})
	List<Venta> findAllByOrderByFechaDescIdDesc();

	@EntityGraph(attributePaths = {"cajero", "lineas", "lineas.producto"})
	Optional<Venta> findWithLineasById(Long id);

	long countByEstado(EstadoVenta estado);

	long countByCajeroAndFechaBetweenAndEstado(Usuario cajero, java.time.LocalDate desde, java.time.LocalDate hasta, EstadoVenta estado);

	@org.springframework.data.jpa.repository.Query("select coalesce(sum(v.total), 0) from Venta v where v.cajero = :cajero and v.fecha between :desde and :hasta and v.estado = :estado")
	java.math.BigDecimal sumTotalByCajeroAndFechaBetweenAndEstado(@org.springframework.data.repository.query.Param("cajero") Usuario cajero, @org.springframework.data.repository.query.Param("desde") java.time.LocalDate desde, @org.springframework.data.repository.query.Param("hasta") java.time.LocalDate hasta, @org.springframework.data.repository.query.Param("estado") EstadoVenta estado);

	long countByFechaBetweenAndEstado(java.time.LocalDate desde, java.time.LocalDate hasta, EstadoVenta estado);

	@org.springframework.data.jpa.repository.Query("select coalesce(sum(v.total), 0) from Venta v where v.fecha between :desde and :hasta and v.estado = :estado")
	java.math.BigDecimal sumTotalByFechaBetweenAndEstado(@org.springframework.data.repository.query.Param("desde") java.time.LocalDate desde, @org.springframework.data.repository.query.Param("hasta") java.time.LocalDate hasta, @org.springframework.data.repository.query.Param("estado") EstadoVenta estado);

	@org.springframework.data.jpa.repository.Query("select v.fecha, coalesce(sum(v.total), 0) from Venta v where v.fecha between :desde and :hasta and v.estado = :estado group by v.fecha")
	java.util.List<Object[]> sumarTotalesPorFechaBetweenAndEstado(@org.springframework.data.repository.query.Param("desde") java.time.LocalDate desde, @org.springframework.data.repository.query.Param("hasta") java.time.LocalDate hasta, @org.springframework.data.repository.query.Param("estado") EstadoVenta estado);

	@org.springframework.data.jpa.repository.Query("select v.fecha, coalesce(sum(v.total), 0) from Venta v where v.cajero = :cajero and v.fecha between :desde and :hasta and v.estado = :estado group by v.fecha")
	java.util.List<Object[]> sumarTotalesPorFechaByCajeroBetweenAndEstado(@org.springframework.data.repository.query.Param("cajero") Usuario cajero, @org.springframework.data.repository.query.Param("desde") java.time.LocalDate desde, @org.springframework.data.repository.query.Param("hasta") java.time.LocalDate hasta, @org.springframework.data.repository.query.Param("estado") EstadoVenta estado);
}