package com.example.kakeibo.category;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// 分类表单：接收"新增 / 编辑分类"页面提交上来的值
// 和 TransactionForm 一样，校验规则用注解写在字段上，
// Controller 里加了 @Valid 就会自动检查，不合格的会放进 BindingResult
public class CategoryForm {

    // 分类名（必须填，最长 30 字，和数据库 name VARCHAR(30) 对应）
    // @NotBlank：不能是 null，也不能是空字符串或者全是空格
    @NotBlank(message = "カテゴリー名を入力してください")
    @Size(max = 30, message = "カテゴリー名は30文字以内で入力してください")
    private String name;

    // 类型：收入 INCOME / 支出 EXPENSE（必须选）
    @NotNull(message = "種類を選択してください")
    private CategoryType type;

    // ===== getter / setter =====

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public CategoryType getType() { return type; }
    public void setType(CategoryType type) { this.type = type; }
}
