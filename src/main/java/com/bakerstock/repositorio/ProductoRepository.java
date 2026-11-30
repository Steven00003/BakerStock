package com.bakerstock.repositorio;

import org.springframework.data.jpa.repository.JpaRepository;

import com.bakerstock.dominio.Producto;

import java.util.List;
import java.util.Optional;

import com.bakerstock.dominio.Receta;

public interface ProductoRepository extends JpaRepository<Producto, Long> {

	Optional<Producto> findByRecetaId(Long recetaId);

	Optional<Producto> findByReceta(Receta receta);

	List<Producto> findAllByOrderByNombreAsc();

	List<Producto> findByStockLessThanEqualOrderByNombreAsc(java.math.BigDecimal stock);

	long countByStockLessThanEqual(java.math.BigDecimal stock);

	long countByStockGreaterThanAndPrecioVentaLessThanEqual(java.math.BigDecimal stock, java.math.BigDecimal precio);

	Optional<Producto> findFirstByStockGreaterThanAndPrecioVentaLessThanEqualOrderByNombreAsc(
			java.math.BigDecimal stock, java.math.BigDecimal precio);
}