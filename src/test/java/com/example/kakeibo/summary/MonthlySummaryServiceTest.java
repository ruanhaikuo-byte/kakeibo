package com.example.kakeibo.summary;

import com.example.kakeibo.category.Category;
import com.example.kakeibo.category.CategoryRepository;
import com.example.kakeibo.category.CategoryType;
import com.example.kakeibo.transaction.Transaction;
import com.example.kakeibo.transaction.TransactionRepository;
import com.example.kakeibo.user.User;
import com.example.kakeibo.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

// MonthlySummaryService 的测试
// @SpringBootTest：启动整个 Spring 应用（数据库用的是 test 配置里的 H2 内存数据库）
// @Transactional：每个测试方法结束后自动回滚，插入的测试数据不会影响下一个测试
@SpringBootTest
@Transactional
class MonthlySummaryServiceTest {

    @Autowired MonthlySummaryService monthlySummaryService;
    @Autowired UserRepository userRepository;
    @Autowired CategoryRepository categoryRepository;
    @Autowired TransactionRepository transactionRepository;

    // 测试用的数据：一个用户 + 三个分类
    Long userId;
    Category food;      // 食費（支出）
    Category transport; // 交通費（支出）
    Category salary;    // 給料（收入）

    // @BeforeEach：每个测试方法运行之前，都先执行一次这里，准备好基础数据
    @BeforeEach
    void setUp() {
        userId = createUser("taro@example.com");
        food = createCategory(userId, "食費", CategoryType.EXPENSE);
        transport = createCategory(userId, "交通費", CategoryType.EXPENSE);
        salary = createCategory(userId, "給料", CategoryType.INCOME);
    }

    @Test
    void 収入と支出の合計と差額が正しく計算される() {
        // 准备：2026 年 12 月的 3 笔记账
        addTransaction(userId, salary, 300000, LocalDate.of(2026, 12, 25));
        addTransaction(userId, food, 1200, LocalDate.of(2026, 12, 1));
        addTransaction(userId, transport, 800, LocalDate.of(2026, 12, 31));

        // 执行
        MonthlySummary summary = monthlySummaryService.summarize(userId, YearMonth.of(2026, 12));

        // 检查
        assertEquals(300000, summary.getIncomeTotal());
        assertEquals(2000, summary.getExpenseTotal());
        assertEquals(298000, summary.getBalance());
    }

    @Test
    void 支出はカテゴリーごとに合算され金額の大きい順に並ぶ() {
        // 食費 3 笔共 5000，交通費 1 笔 3000 → 食費 应该排第一
        addTransaction(userId, food, 1000, LocalDate.of(2026, 12, 2));
        addTransaction(userId, transport, 3000, LocalDate.of(2026, 12, 3));
        addTransaction(userId, food, 1500, LocalDate.of(2026, 12, 10));
        addTransaction(userId, food, 2500, LocalDate.of(2026, 12, 20));
        // 收入不应该出现在饼图里
        addTransaction(userId, salary, 100000, LocalDate.of(2026, 12, 25));

        MonthlySummary summary = monthlySummaryService.summarize(userId, YearMonth.of(2026, 12));
        List<CategoryTotal> totals = summary.getExpenseByCategory();

        assertEquals(2, totals.size());
        assertEquals("食費", totals.get(0).getCategoryName());
        assertEquals(5000, totals.get(0).getAmount());
        assertEquals(62.5, totals.get(0).getPercentage(), 0.001); // 5000 / 8000
        assertEquals("交通費", totals.get(1).getCategoryName());
        assertEquals(3000, totals.get(1).getAmount());
        assertEquals(37.5, totals.get(1).getPercentage(), 0.001); // 3000 / 8000
    }

    @Test
    void 前月と翌月の記録は含まれない() {
        // 只有 12 月的那一笔应该被统计（检查月初、月底的边界）
        addTransaction(userId, food, 999, LocalDate.of(2026, 11, 30));
        addTransaction(userId, food, 100, LocalDate.of(2026, 12, 15));
        addTransaction(userId, food, 999, LocalDate.of(2027, 1, 1));

        MonthlySummary summary = monthlySummaryService.summarize(userId, YearMonth.of(2026, 12));

        assertEquals(100, summary.getExpenseTotal());
    }

    @Test
    void 他のユーザーの記録は含まれない() {
        // 另一个用户在同一个月也记了账
        Long otherUserId = createUser("hanako@example.com");
        Category otherFood = createCategory(otherUserId, "食費", CategoryType.EXPENSE);
        addTransaction(otherUserId, otherFood, 50000, LocalDate.of(2026, 12, 10));

        addTransaction(userId, food, 700, LocalDate.of(2026, 12, 10));

        MonthlySummary summary = monthlySummaryService.summarize(userId, YearMonth.of(2026, 12));

        // 只能看到自己的 700 円
        assertEquals(700, summary.getExpenseTotal());
        assertEquals(1, summary.getExpenseByCategory().size());
    }

    @Test
    void 記録が無い月は全部0になる() {
        MonthlySummary summary = monthlySummaryService.summarize(userId, YearMonth.of(2026, 12));

        assertEquals(0, summary.getIncomeTotal());
        assertEquals(0, summary.getExpenseTotal());
        assertEquals(0, summary.getBalance());
        assertTrue(summary.getExpenseByCategory().isEmpty());
    }

    // ===== 下面是准备测试数据用的辅助方法 =====

    private Long createUser(String email) {
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash("dummy"); // 这里不测登录，密码随便填
        return userRepository.save(user).getId();
    }

    private Category createCategory(Long ownerId, String name, CategoryType type) {
        Category category = new Category();
        category.setUserId(ownerId);
        category.setName(name);
        category.setType(type);
        return categoryRepository.save(category);
    }

    private void addTransaction(Long ownerId, Category category, long amount, LocalDate date) {
        transactionRepository.save(new Transaction(ownerId, category.getId(), amount, date, null));
    }
}
