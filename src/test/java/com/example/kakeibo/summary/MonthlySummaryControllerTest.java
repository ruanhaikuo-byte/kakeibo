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
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// 月度统计页（/summary）的测试
// MockMvc：不用真的启动浏览器，就能模拟"访问某个网址"，并检查返回的结果
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class MonthlySummaryControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired UserRepository userRepository;
    @Autowired CategoryRepository categoryRepository;
    @Autowired TransactionRepository transactionRepository;

    @BeforeEach
    void setUp() {
        // 和 @WithMockUser(username = "taro@example.com") 对应的用户
        User user = new User();
        user.setEmail("taro@example.com");
        user.setPasswordHash("dummy");
        Long userId = userRepository.save(user).getId();

        Category food = new Category();
        food.setUserId(userId);
        food.setName("食費");
        food.setType(CategoryType.EXPENSE);
        categoryRepository.save(food);

        // 2026 年 12 月花了 1,234 円的食費
        transactionRepository.save(new Transaction(userId, food.getId(), 1234L, LocalDate.of(2026, 12, 5), null));
    }

    @Test
    void ログインしていないとログイン画面へリダイレクトされる() throws Exception {
        // 没有 @WithMockUser = 没登录，Spring Security 应该把人赶回登录页
        mockMvc.perform(get("/summary"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    // @WithMockUser：假装已经用这个邮箱登录了
    @Test
    @WithMockUser(username = "taro@example.com")
    void 指定した月の集計が表示される() throws Exception {
        mockMvc.perform(get("/summary").param("month", "2026-12"))
                .andExpect(status().isOk())
                .andExpect(view().name("summary/monthly"))
                // Model 里放的数据对不对
                .andExpect(model().attribute("prevMonth", YearMonth.of(2026, 11)))
                .andExpect(model().attribute("nextMonth", YearMonth.of(2027, 1)))
                .andExpect(model().attribute("chartLabels", List.of("食費")))
                .andExpect(model().attribute("chartValues", List.of(1234L)))
                // 页面上有没有显示出来
                .andExpect(content().string(containsString("2026年12月")))
                .andExpect(content().string(containsString("1,234 円")))
                .andExpect(content().string(containsString("expenseChart")));
    }

    @Test
    @WithMockUser(username = "taro@example.com")
    void 支出が無い月はグラフの代わりにメッセージが出る() throws Exception {
        mockMvc.perform(get("/summary").param("month", "2026-10"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("この月の支出はありません")))
                .andExpect(content().string(not(containsString("<canvas"))));
    }

    @Test
    @WithMockUser(username = "taro@example.com")
    void 月を指定しないと今月が表示される() throws Exception {
        mockMvc.perform(get("/summary"))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("summary"));
    }

    @Test
    @WithMockUser(username = "taro@example.com")
    void 月の形式が間違っていると400エラーになる() throws Exception {
        mockMvc.perform(get("/summary").param("month", "abc"))
                .andExpect(status().isBadRequest());
    }
}
