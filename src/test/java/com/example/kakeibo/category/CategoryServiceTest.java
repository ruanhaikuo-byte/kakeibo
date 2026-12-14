package com.example.kakeibo.category;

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
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// CategoryService 的测试
//
// @SpringBootTest：把整个应用启动起来（数据库用的是测试配置里的 H2 内存数据库）
// @Transactional：每个测试方法结束后自动回滚，测试之间的数据互不影响
@SpringBootTest
@Transactional
class CategoryServiceTest {

    @Autowired
    CategoryService categoryService;
    @Autowired
    CategoryRepository categoryRepository;
    @Autowired
    TransactionRepository transactionRepository;
    @Autowired
    UserRepository userRepository;

    // 两个用户：me 是"自己"，other 是"别人"，用来测试归属检查
    Long me;
    Long other;

    // @BeforeEach：每个测试方法执行前都会先跑一次，准备好测试数据
    @BeforeEach
    void setUp() {
        me = createUser("me@example.com");
        other = createUser("other@example.com");
    }

    // ===== 新增 =====

    @Test
    void 新增的分类排在最后_名字前后空格会被去掉() {
        categoryService.create(me, "食費", CategoryType.EXPENSE);
        categoryService.create(me, "  交通費  ", CategoryType.EXPENSE);

        List<Category> categories = categoryService.findAllByUser(me);
        assertThat(categories).extracting(Category::getName).containsExactly("食費", "交通費");
        assertThat(categories.get(1).getSortOrder()).isGreaterThan(categories.get(0).getSortOrder());
    }

    @Test
    void 同名同类型的分类不能重复新增() {
        categoryService.create(me, "食費", CategoryType.EXPENSE);

        assertThatThrownBy(() -> categoryService.create(me, "食費", CategoryType.EXPENSE))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("同じ名前のカテゴリーが既にあります");
    }

    @Test
    void 类型不同或用户不同时_同名也可以新增() {
        categoryService.create(me, "その他", CategoryType.EXPENSE);
        categoryService.create(me, "その他", CategoryType.INCOME);   // 类型不同 → OK
        categoryService.create(other, "その他", CategoryType.EXPENSE); // 用户不同 → OK

        assertThat(categoryService.findAllByUser(me)).hasSize(2);
        assertThat(categoryService.findAllByUser(other)).hasSize(1);
    }

    // ===== 改名 =====

    @Test
    void 可以改名() {
        Category category = categoryService.create(me, "食費", CategoryType.EXPENSE);

        categoryService.rename(me, category.getId(), "外食");

        assertThat(categoryRepository.findById(category.getId()).get().getName()).isEqualTo("外食");
    }

    @Test
    void 名字不变直接保存也不算重复() {
        Category category = categoryService.create(me, "食費", CategoryType.EXPENSE);

        // 自己和自己同名不应该报错
        categoryService.rename(me, category.getId(), "食費");
    }

    @Test
    void 改成已存在的名字会报错() {
        categoryService.create(me, "食費", CategoryType.EXPENSE);
        Category transport = categoryService.create(me, "交通費", CategoryType.EXPENSE);

        assertThatThrownBy(() -> categoryService.rename(me, transport.getId(), "食費"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("同じ名前のカテゴリーが既にあります");
    }

    @Test
    void 不能修改别人的分类() {
        Category othersCategory = categoryService.create(other, "食費", CategoryType.EXPENSE);

        assertThatThrownBy(() -> categoryService.rename(me, othersCategory.getId(), "乗っ取り"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("不正な操作です");
    }

    // ===== 删除 =====

    @Test
    void 没有记账在用的分类可以删除() {
        Category category = categoryService.create(me, "食費", CategoryType.EXPENSE);

        categoryService.delete(me, category.getId());

        assertThat(categoryRepository.findById(category.getId())).isEmpty();
    }

    @Test
    void 有记账在用的分类不能删除() {
        Category category = categoryService.create(me, "食費", CategoryType.EXPENSE);
        transactionRepository.save(new Transaction(me, category.getId(), 1000L, LocalDate.now(), null));
        transactionRepository.save(new Transaction(me, category.getId(), 500L, LocalDate.now(), null));

        assertThatThrownBy(() -> categoryService.delete(me, category.getId()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("2 件の記録で使われているため削除できません");
        // 分类还在
        assertThat(categoryRepository.findById(category.getId())).isPresent();
    }

    @Test
    void 不能删除别人的分类() {
        Category othersCategory = categoryService.create(other, "食費", CategoryType.EXPENSE);

        assertThatThrownBy(() -> categoryService.delete(me, othersCategory.getId()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("不正な操作です");
        assertThat(categoryRepository.findById(othersCategory.getId())).isPresent();
    }

    @Test
    void 删除不存在的分类会报错() {
        assertThatThrownBy(() -> categoryService.delete(me, 999999L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("カテゴリーが見つかりません");
    }

    // ===== 使用件数 =====

    @Test
    void 可以数出每个分类被多少笔记账使用() {
        Category food = categoryService.create(me, "食費", CategoryType.EXPENSE);
        Category salary = categoryService.create(me, "給料", CategoryType.INCOME);
        transactionRepository.save(new Transaction(me, food.getId(), 1000L, LocalDate.now(), null));

        assertThat(categoryService.countTransactionsByCategory(me))
                .containsEntry(food.getId(), 1L)
                .containsEntry(salary.getId(), 0L);
    }

    // 辅助方法：建一个测试用户，返回它的 id
    private Long createUser(String email) {
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash("dummy");
        return userRepository.save(user).getId();
    }
}
