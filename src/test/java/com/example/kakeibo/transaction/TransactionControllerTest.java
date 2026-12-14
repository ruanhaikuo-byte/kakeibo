package com.example.kakeibo.transaction;

import com.example.kakeibo.category.Category;
import com.example.kakeibo.category.CategoryRepository;
import com.example.kakeibo.user.User;
import com.example.kakeibo.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * TransactionController 的测试：模拟浏览器发请求，确认出错时用户看到的是"友好提示"，而不是 500 页面。
 *
 * <p>@AutoConfigureMockMvc：准备一个 MockMvc，可以不启动真正的服务器就模拟发 HTTP 请求</p>
 * <p>@WithMockUser(username = "me@example.com")：假装已经用这个邮箱登录了</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@WithMockUser(username = "me@example.com")
class TransactionControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private TransactionRepository transactionRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private CategoryRepository categoryRepository;

    private Category myCategory;
    private Transaction othersTransaction;
    private Category otherCategory;

    @BeforeEach
    void setUp() {
        // 登录用户"我"，以及另一个用户"别人"
        User me = TestData.createUser(userRepository, "me@example.com");
        User other = TestData.createUser(userRepository, "other@example.com");
        myCategory = TestData.createCategory(categoryRepository, me.getId(), "食費");
        otherCategory = TestData.createCategory(categoryRepository, other.getId(), "食費");
        othersTransaction = transactionRepository.save(
                new Transaction(other.getId(), otherCategory.getId(), 500L, LocalDate.of(2026, 12, 1), null));
    }

    @Test
    void 一覧ページが表示できる() throws Exception {
        mockMvc.perform(get("/transactions"))
                .andExpect(status().isOk())
                .andExpect(view().name("transactions/list"));
    }

    @Test
    void 存在しない記録の編集画面は一覧に戻ってメッセージを表示() throws Exception {
        mockMvc.perform(get("/transactions/999999/edit"))
                // 不再是 500，而是重定向（302）回一览页
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/transactions"))
                // 并且带着错误提示
                .andExpect(flash().attribute("errorMessage", "記録が見つかりません"));
    }

    @Test
    void 他人の記録を削除しようとすると一覧に戻ってメッセージを表示() throws Exception {
        mockMvc.perform(post("/transactions/" + othersTransaction.getId() + "/delete").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/transactions"))
                .andExpect(flash().attribute("errorMessage", "記録が見つかりません"));
    }

    @Test
    void 一覧ページにフラッシュのエラーメッセージが表示される() throws Exception {
        // 模拟"重定向过来时带着 errorMessage"，确认 list.html 会把它显示出来
        mockMvc.perform(get("/transactions").flashAttr("errorMessage", "記録が見つかりません"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("記録が見つかりません")));
    }

    @Test
    void 他人のカテゴリーで追加するとフォームにエラー表示() throws Exception {
        mockMvc.perform(post("/transactions").with(csrf())
                        .param("categoryId", otherCategory.getId().toString())
                        .param("amount", "1000")
                        .param("transactionDate", "2026-12-01"))
                // 回到表单页（200），而不是 500
                .andExpect(status().isOk())
                .andExpect(view().name("transactions/form"))
                .andExpect(model().attribute("errorMessage", "不正なカテゴリーです"))
                .andExpect(content().string(containsString("不正なカテゴリーです")));
    }

    @Test
    void 正しい内容なら追加して一覧に戻る() throws Exception {
        mockMvc.perform(post("/transactions").with(csrf())
                        .param("categoryId", myCategory.getId().toString())
                        .param("amount", "1000")
                        .param("transactionDate", "2026-12-01"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/transactions"));
    }
}
