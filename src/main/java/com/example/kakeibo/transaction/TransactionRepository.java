package com.example.kakeibo.transaction;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {
    List<Transaction> findByUserIdOrderByTransactionDateDesc(Long userId);

    // 数一数有多少笔记账用了这个分类（分类管理页显示件数、判断能不能删除时用）
    // 方法名会自动变成 SQL：SELECT COUNT(*) FROM transactions WHERE category_id = ?
    long countByCategoryId(Long categoryId);
}