package com.example.kakeibo.summary;

import java.time.YearMonth;
import java.util.List;

// 一个月的统计结果，把月度统计页需要的数据都装在一起
// Service 负责算出它，Controller 把它交给页面
public class MonthlySummary {

    // 统计的是哪个月，例如 2026-12
    // YearMonth 是 Java 自带的"年 + 月"类型，没有"日"
    private final YearMonth month;

    // 本月收入合计（单位：円）
    private final long incomeTotal;

    // 本月支出合计（单位：円）
    private final long expenseTotal;

    // 本月支出按分类汇总的结果，已经按金额从大到小排好，饼图直接用
    private final List<CategoryTotal> expenseByCategory;

    public MonthlySummary(YearMonth month, long incomeTotal, long expenseTotal,
                          List<CategoryTotal> expenseByCategory) {
        this.month = month;
        this.incomeTotal = incomeTotal;
        this.expenseTotal = expenseTotal;
        this.expenseByCategory = expenseByCategory;
    }

    public YearMonth getMonth() { return month; }
    public long getIncomeTotal() { return incomeTotal; }
    public long getExpenseTotal() { return expenseTotal; }
    public List<CategoryTotal> getExpenseByCategory() { return expenseByCategory; }

    // 收支差额 = 收入 - 支出（结果是负数就说明这个月花超了）
    // 它可以由上面两个数算出来，所以不单独存一个字段，用的时候现算
    // 页面里写 ${summary.balance} 就会调用这个方法
    public long getBalance() {
        return incomeTotal - expenseTotal;
    }
}
