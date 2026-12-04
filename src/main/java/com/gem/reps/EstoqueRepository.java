package com.gem.reps;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.gem.model.Estoque;

import java.util.List;
import java.util.Optional;

public interface EstoqueRepository extends JpaRepository<Estoque, Integer> {
    List<Estoque> findByPrincipioAtivoIgnoreCase(String principioAtivo);
    Optional<Estoque> findFirstByPrincipioAtivoIgnoreCase(String principioAtivo);
    List<Estoque> findByMedicamentoIdOrderByIdAsc(Integer medicamentoId);

    @Query("SELECT e FROM Estoque e LEFT JOIN FETCH e.medicamento m " +
       "WHERE m IS NULL OR m.ativo = true ORDER BY e.id")
    List<Estoque> findAllAtivos();

    // US-22: Busca por princípio ativo (parcial, case-insensitive)
    @Query("SELECT e FROM Estoque e LEFT JOIN FETCH e.medicamento m " +
           "WHERE (m IS NULL OR m.ativo = true) " +
           "AND LOWER(COALESCE(e.principioAtivo, m.principioAtivo, '')) LIKE LOWER(CONCAT('%', :termo, '%')) " +
           "ORDER BY e.id")
    List<Estoque> findAtivosByPrincipioAtivoContaining(String termo);

    // Alerta de vencimento: lotes cuja data_validade seja exatamente a data informada
    @Query("SELECT e FROM Estoque e LEFT JOIN FETCH e.medicamento " +
           "WHERE e.dataValidade = :data " +
           "ORDER BY e.principioAtivo")
    List<Estoque> findByDataValidade(@org.springframework.data.repository.query.Param("data") java.time.LocalDate data);

    // Alerta crítico: lotes cuja data_validade esteja dentro do intervalo informado (ex: mês atual)
    @Query("SELECT e FROM Estoque e LEFT JOIN FETCH e.medicamento " +
           "WHERE e.dataValidade BETWEEN :inicio AND :fim " +
           "ORDER BY e.dataValidade ASC, e.principioAtivo ASC")
    List<Estoque> findByDataValidadeBetween(
            @org.springframework.data.repository.query.Param("inicio") java.time.LocalDate inicio,
            @org.springframework.data.repository.query.Param("fim") java.time.LocalDate fim);

    // Alerta de vencidos: lotes ativos com saldo cuja data_validade já passou
    @Query("SELECT e FROM Estoque e LEFT JOIN FETCH e.medicamento m " +
           "WHERE e.dataValidade < :data " +
           "AND (m IS NULL OR m.ativo = true) " +
           "AND e.quantidade > 0 " +
           "ORDER BY e.dataValidade ASC, e.principioAtivo ASC")
    List<Estoque> findVencidos(@org.springframework.data.repository.query.Param("data") java.time.LocalDate data);
}
