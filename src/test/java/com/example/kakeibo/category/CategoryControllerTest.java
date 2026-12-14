package com.example.kakeibo.category;

import com.example.kakeibo.transaction.Transaction;
import com.example.kakeibo.transaction.TransactionRepository;
import com.example.kakeibo.user.User;
import com.example.kakeibo.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// 分类管理页面的测试：模拟浏览器发请求，检查返回的页面和跳转
//
// @AutoConfigureMockMvc：准备一个 MockMvc，不用真的启动服务器也能"假装"访问网址
// @WithMockUser：假装已经用 me@example.com 登录了（用户名就是登录用的邮箱）
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@WithMockUser(username = "me@example.com")
class CategoryControllerTest {

    @Autowired
    MockMvc mockMvc;
    @Autowired
    CategoryRepository categoryRepository;
    @Autowired
    TransactionRepository transactionRepository;
    @Autowired
    UserRepository userRepository;

    Long me;
    Long other;

    @BeforeEach
    void setUp() {
        me = createUser("me@example.com");
        other = createUser("other@example.com");
    }

    @Test
    void 一览页显示自己的分类_不显示别人的() throws Exception {
        createCategory(me, "自分の食費", CategoryType.EXPENSE);
        createCategory(other, "他人の食費", CategoryType.EXPENSE);

        mockMvc.perform(get("/categories"))
                .andExpect(status().isOk())
                .andExpect(view().name("categories/list"))
                .andExpect(content().string(containsString("自分の食費")))
                .andExpect(content().string(not(containsString("他人の食費"))));
    }

    @Test
    @WithAnonymousUser // 覆盖类上的 @WithMockUser：这个测试模拟"没登录"的状态
    void 没登录时访问会被带到登录页() throws Exception {
        mockMvc.perform(get("/categories"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void 新增表单可以打开() throws Exception {
        mockMvc.perform(get("/categories/new"))
                .andExpect(status().isOk())
                .andExpect(view().name("categories/form"));
    }

    @Test
    void 新增成功后回到一览页() throws Exception {
        // .with(csrf())：带上 CSRF 令牌。真实页面里 th:action 会自动加，测试里要手动加
        mockMvc.perform(post("/categories").with(csrf())
                        .param("name", "ペット")
                        .param("type", "EXPENSE"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/categories"))
                .andExpect(flash().attribute("successMessage", "カテゴリーを追加しました"));

        assertThat(categoryRepository.findByUserIdOrderBySortOrder(me))
                .extracting(Category::getName).contains("ペット");
    }

    @Test
    void 名字为空时回到表单显示错误() throws Exception {
        mockMvc.perform(post("/categories").with(csrf())
                        .param("name", "  ")
                        .param("type", "EXPENSE"))
                .andExpect(status().isOk())
                .andExpect(view().name("categories/form"))
                .andExpect(model().attributeHasFieldErrors("categoryForm", "name"));
    }

    @Test
    void 同名时回到表单显示错误() throws Exception {
        createCategory(me, "食費", CategoryType.EXPENSE);

        mockMvc.perform(post("/categories").with(csrf())
                        .param("name", "食費")
                        .param("type", "EXPENSE"))
                .andExpect(status().isOk())
                .andExpect(view().name("categories/form"))
                .andExpect(model().attribute("errorMessage", "同じ名前のカテゴリーが既にあります"));
    }

    @Test
    void 编辑表单里有原来的名字() throws Exception {
        Category category = createCategory(me, "食費", CategoryType.EXPENSE);

        mockMvc.perform(get("/categories/{id}/edit", category.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"食費\"")));
    }

    @Test
    void 改名成功() throws Exception {
        Category category = createCategory(me, "食費", CategoryType.EXPENSE);

        mockMvc.perform(post("/categories/{id}/edit", category.getId()).with(csrf())
                        .param("name", "外食")
                        .param("type", "INCOME")) // 就算有人篡改类型，也不会被改掉
                .andExpect(redirectedUrl("/categories"));

        Category updated = categoryRepository.findById(category.getId()).get();
        assertThat(updated.getName()).isEqualTo("外食");
        assertThat(updated.getType()).isEqualTo(CategoryType.EXPENSE);
    }

    @Test
    void 打开别人的分类的编辑页会被拒绝() throws Exception {
        Category othersCategory = createCategory(other, "食費", CategoryType.EXPENSE);

        mockMvc.perform(get("/categories/{id}/edit", othersCategory.getId()))
                .andExpect(redirectedUrl("/categories"))
                .andExpect(flash().attribute("errorMessage", "不正な操作です"));
    }

    @Test
    void 删除没人用的分类() throws Exception {
        Category category = createCategory(me, "食費", CategoryType.EXPENSE);

        mockMvc.perform(post("/categories/{id}/delete", category.getId()).with(csrf()))
                .andExpect(redirectedUrl("/categories"))
                .andExpect(flash().attribute("successMessage", "カテゴリーを削除しました"));

        assertThat(categoryRepository.findById(category.getId())).isEmpty();
    }

    @Test
    void 删除有记账在用的分类时显示原因() throws Exception {
        Category category = createCategory(me, "食費", CategoryType.EXPENSE);
        transactionRepository.save(new Transaction(me, category.getId(), 1000L, LocalDate.now(), null));

        mockMvc.perform(post("/categories/{id}/delete", category.getId()).with(csrf()))
                .andExpect(redirectedUrl("/categories"))
                .andExpect(flash().attribute("errorMessage", containsString("削除できません")));

        assertThat(categoryRepository.findById(category.getId())).isPresent();
    }

    @Test
    void 删除别人的分类会被拒绝() throws Exception {
        Category othersCategory = createCategory(other, "食費", CategoryType.EXPENSE);

        mockMvc.perform(post("/categories/{id}/delete", othersCategory.getId()).with(csrf()))
                .andExpect(flash().attribute("errorMessage", "不正な操作です"));

        assertThat(categoryRepository.findById(othersCategory.getId())).isPresent();
    }

    // ===== 辅助方法 =====

    private Long createUser(String email) {
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash("dummy");
        return userRepository.save(user).getId();
    }

    private Category createCategory(Long userId, String name, CategoryType type) {
        Category category = new Category();
        category.setUserId(userId);
        category.setName(name);
        category.setType(type);
        category.setSortOrder(0);
        return categoryRepository.save(category);
    }
}
