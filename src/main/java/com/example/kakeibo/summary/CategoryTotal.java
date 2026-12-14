package com.example.kakeibo.summary;

// 饼图里的"一块"：某个分类在这个月一共花了多少钱
// 例：categoryName = "食費"，amount = 32000，percentage = 45.7
//
// 这个类只用来装数据、传给页面显示，不对应数据库里的表，所以没有 @Entity
public class CategoryTotal {

    // 分类名（饼图的标签）
    private final String categoryName;

    // 这个分类本月的合计金额（单位：円）
    private final long amount;

    // 占本月支出总额的百分比，例如 45.7 表示 45.7%
    private final double percentage;

    public CategoryTotal(String categoryName, long amount, double percentage) {
        this.categoryName = categoryName;
        this.amount = amount;
        this.percentage = percentage;
    }

    // 只有 getter，没有 setter：数据算好之后就不允许再改了
    // Thymeleaf 页面里写 ${c.categoryName}，实际调用的就是 getCategoryName()
    public String getCategoryName() { return categoryName; }
    public long getAmount() { return amount; }
    public double getPercentage() { return percentage; }
}
