package com.example.kakeibo.transaction;

import com.example.kakeibo.category.Category;
import com.example.kakeibo.category.CategoryRepository;
import com.example.kakeibo.common.BusinessException;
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

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Controller
public class TransactionController {
    private final TransactionService transactionService;
    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;

    public TransactionController(TransactionService transactionService,
                                 UserRepository userRepository,
                                 CategoryRepository categoryRepository) {
        this.transactionService = transactionService;
        this.userRepository = userRepository;
        this.categoryRepository = categoryRepository;
    }

    // ===== 记账一览页 =====
    // 浏览器访问 GET /transactions 时，执行这个方法
    // 方法名用小写开头的 list：Java 的习惯是"类名大写开头、方法名小写开头"，
    // 而且 List 和 java.util.List 同名，容易看混
    @GetMapping("/transactions")
    public String list(Authentication authentication, Model model) {
        // 第 1 步：取出当前登录用户的 id
        Long userId = getCurrentUserId(authentication);
        // 第 2 步：向 Service 要这个用户的全部记账
        List<Transaction> transactions = transactionService.findAllByUser(userId);
        // 第 3 步：放进 Model，页面里用 ${transactions} 取
        model.addAttribute("transactions", transactions);
        // 第 4 步：再放一份"分类 id → 分类名"的对照表，页面显示分类名用
        model.addAttribute("categoryNames", buildCategoryNameMap(userId));
        // 第 5 步：返回页面名，对应 templates/transactions/list.html
        return "transactions/list";
    }

    // 辅助方法：生成"分类 id → 分类名"的对照表
    private Map<Long, String> buildCategoryNameMap(Long userId) {
        Map<Long, String> map = new HashMap<>();
        for (Category category : categoryRepository.findByUserIdOrderBySortOrder(userId)) {
            map.put(category.getId(), category.getName());
        }
        return map;
    }

    // ===== 新增：显示表单 =====
    // 浏览器访问 GET /transactions/new 时执行
    @GetMapping("/transactions/new")
    public String showCreateForm(Authentication authentication, Model model) {
        Long userId = getCurrentUserId(authentication);

        // 放一个空表单进去，页面的输入框会绑定到它上面
        // 名字 "transactionForm" 要和页面里 th:object 的名字一致
        model.addAttribute("transactionForm", new TransactionForm());

        // 放入分类下拉框、提交地址、页面标题
        prepareForm(model, userId, "/transactions", "記録を追加");

        // 对应 templates/transactions/form.html
        return "transactions/form";
    }
    // ===== 新增：保存 =====
    // 表单提交 POST /transactions 时执行
    @PostMapping("/transactions")
    public String create(@Valid TransactionForm transactionForm, BindingResult bindingResult,
                         Model model, Authentication authentication) {
        Long userId = getCurrentUserId(authentication);

        // 第 1 步：表单校验（@NotNull、@Positive 等注解）没通过，回到表单页显示错误
        if (bindingResult.hasErrors()) {
            prepareForm(model, userId, "/transactions", "記録を追加");
            return "transactions/form";
        }

        // 第 2 步：交给 Service 保存
        try {
            transactionService.create(
                    userId,
                    transactionForm.getCategoryId(),
                    transactionForm.getAmount(),
                    transactionForm.getTransactionDate(),
                    transactionForm.getMemo()
            );
        } catch (BusinessException e) {
            // Service 判断出业务错误（比如分类不属于当前用户）：
            // 不让它变成 500 错误页面，而是回到表单页，把提示放进 errorMessage，
            // form.html 顶部的红色提示框会显示它，用户刚才填的内容也还在
            model.addAttribute("errorMessage", e.getMessage());
            prepareForm(model, userId, "/transactions", "記録を追加");
            return "transactions/form";
        }

        // 第 3 步：保存成功，跳回一览页
        return "redirect:/transactions";
    }

    // ===== 编辑：显示表单 =====
    // 浏览器访问 GET /transactions/{id}/edit 时执行
    // 如果记录不存在或不是自己的，getOwned 会抛 BusinessException，
    // 这里不用 try-catch，交给 GlobalExceptionHandler 统一处理（跳回一览页并显示提示）
    @GetMapping("/transactions/{id}/edit")
    public String showEditForm(@PathVariable Long id, Authentication authentication, Model model) {
        Long userId = getCurrentUserId(authentication);
        // 取出这条记录（顺便检查是不是当前用户的）
        Transaction transaction = transactionService.getOwned(userId, id);
        // 把记录里的值复制到表单对象，页面打开时输入框里就有原来的值
        TransactionForm form = new TransactionForm();
        form.setCategoryId(transaction.getCategoryId());
        form.setAmount(transaction.getAmount());
        form.setTransactionDate(transaction.getTransactionDate());
        form.setMemo(transaction.getMemo());
        model.addAttribute("transactionForm", form);
        prepareForm(model, userId, "/transactions/" + id + "/edit", "記録を編集");

        return "transactions/form";
    }

    // ===== 编辑：保存修改 =====
    @PostMapping("/transactions/{id}/edit")
    public String update(@PathVariable Long id,
                         @Valid TransactionForm transactionForm, BindingResult bindingResult,
                         Model model, Authentication authentication) {
        Long userId = getCurrentUserId(authentication);

        if (bindingResult.hasErrors()) {
            prepareForm(model, userId, "/transactions/" + id + "/edit", "記録を編集");
            return "transactions/form";
        }

        try {
            transactionService.update(
                    userId,
                    id,
                    transactionForm.getCategoryId(),
                    transactionForm.getAmount(),
                    transactionForm.getTransactionDate(),
                    transactionForm.getMemo()
            );
        } catch (BusinessException e) {
            // 和新增一样：业务错误时回到表单页，在顶部显示提示
            model.addAttribute("errorMessage", e.getMessage());
            prepareForm(model, userId, "/transactions/" + id + "/edit", "記録を編集");
            return "transactions/form";
        }
        return "redirect:/transactions";
    }

    // ===== 删除 =====
    // 记录不存在或不是自己的时候，同样交给 GlobalExceptionHandler 处理
    @PostMapping("/transactions/{id}/delete")
    public String delete(@PathVariable Long id, Authentication authentication) {
        Long userId = getCurrentUserId(authentication);
        transactionService.delete(userId, id);
        return "redirect:/transactions";
    }

    // 访问网站根目录时，直接跳到一览页
    @GetMapping("/")
    public String home() {
        return "redirect:/transactions";
    }

    // 辅助方法：表单页（新增、编辑共用）需要的数据
    private void prepareForm(Model model, Long userId, String formAction, String pageTitle) {
        // 当前用户的分类，按排序号排好，给下拉框用
        model.addAttribute("categories", categoryRepository.findByUserIdOrderBySortOrder(userId));
        // 表单提交到哪个地址
        model.addAttribute("formAction", formAction);
        // 页面标题
        model.addAttribute("pageTitle", pageTitle);
    }

    // 取出当前登录用户的 id
    // 参数 authentication：Spring Security 提供，里面记着"当前登录的是谁"
    private Long getCurrentUserId(Authentication authentication) {
        // 第 1 步：取出登录名。你的系统用邮箱登录，所以这里拿到的是邮箱
        String email = authentication.getName();
        //第 2 步：用邮箱去数据库查用户，结果装在 Optional（盒子）里
        Optional<User> optional = userRepository.findByEmail(email);
        // 第 3 步：盒子是空的，说明登录的用户在数据库里找不到
        // 正常情况不会发生，所以抛 IllegalStateException（表示"系统状态不对"）
        if (!optional.isPresent()) {
            throw new IllegalStateException("ログインユーザーが見つかりません");
        }
        // 第 4 步：取出用户，返回他的 id
        return optional.get().getId();
    }

}
