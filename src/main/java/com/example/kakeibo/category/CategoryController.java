package com.example.kakeibo.category;

import com.example.kakeibo.user.User;
import com.example.kakeibo.user.UserRepository;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

// 分类管理页面的 Controller
//
// 网址一览（和记账 /transactions 的设计完全对称，方便对照着看）：
//   GET  /categories              分类一览
//   GET  /categories/new          新增表单
//   POST /categories              新增保存
//   GET  /categories/{id}/edit    编辑表单
//   POST /categories/{id}/edit    编辑保存
//   POST /categories/{id}/delete  删除
@Controller
public class CategoryController {

    private final CategoryService categoryService;
    private final UserRepository userRepository;

    public CategoryController(CategoryService categoryService, UserRepository userRepository) {
        this.categoryService = categoryService;
        this.userRepository = userRepository;
    }

    // ===== 分类一览 =====
    @GetMapping("/categories")
    public String list(Authentication authentication, Model model) {
        Long userId = getCurrentUserId(authentication);
        // 全部分类（页面里再按"支出 / 收入"分成两张表显示）
        model.addAttribute("categories", categoryService.findAllByUser(userId));
        // 每个分类被多少笔记账使用：页面里用 ${usageCounts[c.id]} 取
        model.addAttribute("usageCounts", categoryService.countTransactionsByCategory(userId));
        // 页面分两张表：先支出、后收入（List.of 写死顺序，比依赖枚举定义的顺序更直观）
        model.addAttribute("types", List.of(CategoryType.EXPENSE, CategoryType.INCOME));
        return "categories/list";
    }

    // ===== 新增：显示表单 =====
    @GetMapping("/categories/new")
    public String showCreateForm(Model model) {
        CategoryForm form = new CategoryForm();
        // 默认选中"支出"，因为平时新加的大多是支出分类
        form.setType(CategoryType.EXPENSE);
        model.addAttribute("categoryForm", form);
        prepareForm(model, "/categories", "カテゴリーを追加", false);
        return "categories/form";
    }

    // ===== 新增：保存 =====
    // RedirectAttributes：重定向（redirect:）之后，普通的 Model 里的值会丢失。
    // 用 addFlashAttribute 放进去的值可以"带到下一个页面显示一次"，适合放"追加しました"这种提示
    @PostMapping("/categories")
    public String create(@Valid CategoryForm categoryForm, BindingResult bindingResult,
                         Model model, Authentication authentication,
                         RedirectAttributes redirectAttributes) {
        Long userId = getCurrentUserId(authentication);

        // 第 1 步：注解校验没通过（比如名字为空），回到表单页显示错误
        if (bindingResult.hasErrors()) {
            prepareForm(model, "/categories", "カテゴリーを追加", false);
            return "categories/form";
        }

        // 第 2 步：交给 Service 保存。同名等业务错误会抛 IllegalArgumentException
        try {
            categoryService.create(userId, categoryForm.getName(), categoryForm.getType());
        } catch (IllegalArgumentException e) {
            // 把错误消息放进页面，用户输入的内容还保留在表单里，改一下就能重新提交
            model.addAttribute("errorMessage", e.getMessage());
            prepareForm(model, "/categories", "カテゴリーを追加", false);
            return "categories/form";
        }

        // 第 3 步：成功，回到一览页，并显示一次成功提示
        redirectAttributes.addFlashAttribute("successMessage", "カテゴリーを追加しました");
        return "redirect:/categories";
    }

    // ===== 编辑：显示表单 =====
    @GetMapping("/categories/{id}/edit")
    public String showEditForm(@PathVariable Long id, Authentication authentication,
                               Model model, RedirectAttributes redirectAttributes) {
        Long userId = getCurrentUserId(authentication);

        Category category;
        try {
            // 取出分类并确认是自己的（不存在 / 别人的 → 抛异常）
            category = categoryService.getOwned(userId, id);
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/categories";
        }

        // 把现在的值填进表单，页面打开时输入框里就有原来的名字
        CategoryForm form = new CategoryForm();
        form.setName(category.getName());
        form.setType(category.getType());
        model.addAttribute("categoryForm", form);
        prepareForm(model, "/categories/" + id + "/edit", "カテゴリーを編集", true);
        return "categories/form";
    }

    // ===== 编辑：保存 =====
    @PostMapping("/categories/{id}/edit")
    public String update(@PathVariable Long id,
                         @Valid CategoryForm categoryForm, BindingResult bindingResult,
                         Model model, Authentication authentication,
                         RedirectAttributes redirectAttributes) {
        Long userId = getCurrentUserId(authentication);

        if (bindingResult.hasErrors()) {
            prepareForm(model, "/categories/" + id + "/edit", "カテゴリーを編集", true);
            return "categories/form";
        }

        try {
            // 只传名字：类型不允许修改（原因见 CategoryService.rename 的注释）
            categoryService.rename(userId, id, categoryForm.getName());
        } catch (IllegalArgumentException e) {
            model.addAttribute("errorMessage", e.getMessage());
            prepareForm(model, "/categories/" + id + "/edit", "カテゴリーを編集", true);
            return "categories/form";
        }

        redirectAttributes.addFlashAttribute("successMessage", "カテゴリーを更新しました");
        return "redirect:/categories";
    }

    // ===== 删除 =====
    @PostMapping("/categories/{id}/delete")
    public String delete(@PathVariable Long id, Authentication authentication,
                         RedirectAttributes redirectAttributes) {
        Long userId = getCurrentUserId(authentication);
        try {
            categoryService.delete(userId, id);
            redirectAttributes.addFlashAttribute("successMessage", "カテゴリーを削除しました");
        } catch (IllegalArgumentException e) {
            // 比如"还有记账在用这个分类"，把原因显示在一览页上
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }
        // 不管成功还是失败，都回到一览页
        return "redirect:/categories";
    }

    // 辅助方法：表单页（新增、编辑共用）需要的数据
    // isEdit = true 时，页面上的"種類"只显示、不能选（编辑时不允许改类型）
    private void prepareForm(Model model, String formAction, String pageTitle, boolean isEdit) {
        model.addAttribute("formAction", formAction);
        model.addAttribute("pageTitle", pageTitle);
        model.addAttribute("isEdit", isEdit);
    }

    // 取出当前登录用户的 id（和 TransactionController 里的写法一样）
    private Long getCurrentUserId(Authentication authentication) {
        String email = authentication.getName();
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalStateException("ログインユーザーが見つかりません"));
        return user.getId();
    }
}
