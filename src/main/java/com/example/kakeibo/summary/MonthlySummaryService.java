package com.example.kakeibo.summary;

import com.example.kakeibo.category.Category;
import com.example.kakeibo.category.CategoryRepository;
import com.example.kakeibo.category.CategoryType;
import com.example.kakeibo.transaction.Transaction;
import com.example.kakeibo.transaction.TransactionRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// 月度统计的业务逻辑：
// 把某个用户某个月的记账全部取出来，算出
//   ① 收入合计 ② 支出合计 ③ 支出按分类的合计（饼图用）
@Service
public class MonthlySummaryService {

    private final TransactionRepository transactionRepository;
    private final CategoryRepository categoryRepository;

    // 构造方法注入：Spring 启动时会自动把两个 Repository 传进来
    public MonthlySummaryService(TransactionRepository transactionRepository,
                                 CategoryRepository categoryRepository) {
        this.transactionRepository = transactionRepository;
        this.categoryRepository = categoryRepository;
    }

    // 统计某个用户某个月的收支
    // 参数 userId：当前登录用户的 id（只统计他自己的数据）
    // 参数 month：要统计的月份，例如 YearMonth.of(2026, 12)
    public MonthlySummary summarize(Long userId, YearMonth month) {

        // 第 1 步：算出这个月的第一天和最后一天
        // atDay(1) → 2026-12-01；atEndOfMonth() → 2026-12-31
        // atEndOfMonth 会自动处理大小月和闰年（2 月可能是 28 或 29 号）
        LocalDate firstDay = month.atDay(1);
        LocalDate lastDay = month.atEndOfMonth();

        // 第 2 步：取出这个用户在这段日期内的全部记账
        // 条件里带着 userId，所以别人的记账绝对不会混进来
        List<Transaction> transactions =
                transactionRepository.findByUserIdAndTransactionDateBetween(userId, firstDay, lastDay);

        // 第 3 步：准备"分类 id → 分类"的对照表
        // 记账里只存了 categoryId（数字），要靠它查出分类名和类型（收入/支出）
        Map<Long, Category> categoryById = new HashMap<>();
        for (Category category : categoryRepository.findByUserIdOrderBySortOrder(userId)) {
            categoryById.put(category.getId(), category);
        }

        // 第 4 步：一笔一笔地加起来
        long incomeTotal = 0;
        long expenseTotal = 0;
        // "分类名 → 本月支出合计"
        // 用 LinkedHashMap 而不是 HashMap：它会记住放进去的先后顺序，结果更稳定
        Map<String, Long> expenseByCategoryName = new LinkedHashMap<>();

        for (Transaction t : transactions) {
            Category category = categoryById.get(t.getCategoryId());
            // 正常情况下一定能找到分类（数据库有外键约束），这里只是保险起见
            if (category == null) {
                continue;
            }

            if (category.getType() == CategoryType.INCOME) {
                // 收入：只加到收入合计里，饼图不显示收入
                incomeTotal += t.getAmount();
            } else {
                // 支出：加到支出合计里，同时按分类名累加
                expenseTotal += t.getAmount();
                // merge 的意思：
                //   这个分类名还没出现过 → 放入 t.getAmount()
                //   已经出现过 → 用 Long::sum 把旧值和新值加起来
                expenseByCategoryName.merge(category.getName(), t.getAmount(), Long::sum);
            }
        }

        // 第 5 步：把 Map 变成 CategoryTotal 的列表，并算出百分比
        List<CategoryTotal> expenseByCategory = new ArrayList<>();
        for (Map.Entry<String, Long> entry : expenseByCategoryName.entrySet()) {
            long amount = entry.getValue();
            // 百分比 = 这个分类的金额 ÷ 支出总额 × 100
            // 写成 100.0（小数）而不是 100：整数相除会把小数部分直接丢掉
            // 能走到这里说明至少有一笔支出，所以 expenseTotal 不会是 0，不用担心除以 0
            double percentage = amount * 100.0 / expenseTotal;
            expenseByCategory.add(new CategoryTotal(entry.getKey(), amount, percentage));
        }

        // 第 6 步：按金额从大到小排序，饼图和表格里花得最多的分类排在最前面
        // comparingLong(...)：按金额比较（从小到大）；reversed()：反过来变成从大到小
        expenseByCategory.sort(Comparator.comparingLong(CategoryTotal::getAmount).reversed());

        // 第 7 步：把结果打包返回
        return new MonthlySummary(month, incomeTotal, expenseTotal, expenseByCategory);
    }
}
