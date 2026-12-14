package com.example.kakeibo.transaction;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {
    List<Transaction> findByUserIdOrderByTransactionDateDesc(Long userId);

    // 查询某个用户在某段日期内（含首尾两天）的全部记账，月度统计页用
    // Spring Data JPA 会根据方法名自动生成 SQL，大致相当于：
    //   SELECT * FROM transactions
    //   WHERE user_id = ? AND transaction_date BETWEEN ? AND ?
    // 方法名拆开读：findBy / UserId / And / TransactionDate / Between
    List<Transaction> findByUserIdAndTransactionDateBetween(Long userId, LocalDate start, LocalDate end);
}