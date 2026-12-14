package com.example.kakeibo.transaction;

import com.example.kakeibo.category.Category;
import com.example.kakeibo.category.CategoryRepository;
import com.example.kakeibo.common.BusinessException;
import com.example.kakeibo.user.User;
import com.example.kakeibo.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * TransactionService 的测试：确认"不合规的操作"会抛出 BusinessException（带日语提示），
 * 而不是别的异常。只要是 BusinessException，页面就能友好地显示提示。
 *
 * <p>@SpringBootTest：启动整个 Spring 应用（数据库用 H2，见 src/test/resources/application.properties）</p>
 * <p>@Transactional：每个测试结束后自动回滚，数据不会互相影响</p>
 */
@SpringBootTest
@Transactional
class TransactionServiceTest {

    @Autowired
    private TransactionService transactionService;
    @Autowired
    private TransactionRepository transactionRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private CategoryRepository categoryRepository;

    // 两个用户：我（me）和别人（other），各有一个分类
    private User me;
    private User other;
    private Category myCategory;
    private Category otherCategory;

    // @BeforeEach：每个 @Test 运行之前都会先执行一次，用来准备数据
    @BeforeEach
    void setUp() {
        me = TestData.createUser(userRepository, "me@example.com");
        other = TestData.createUser(userRepository, "other@example.com");
        myCategory = TestData.createCategory(categoryRepository, me.getId(), "食費");
        otherCategory = TestData.createCategory(categoryRepository, other.getId(), "食費");
    }

    @Test
    void 正常に追加できる() {
        transactionService.create(me.getId(), myCategory.getId(), 1000L, LocalDate.of(2026, 12, 1), "ランチ");

        assertThat(transactionService.findAllByUser(me.getId())).hasSize(1);
    }

    @Test
    void 他人のカテゴリーで追加するとBusinessException() {
        assertThatThrownBy(() ->
                transactionService.create(me.getId(), otherCategory.getId(), 1000L, LocalDate.of(2026, 12, 1), null))
                .isInstanceOf(BusinessException.class)
                .hasMessage("不正なカテゴリーです");
    }

    @Test
    void 存在しないカテゴリーで追加するとBusinessException() {
        assertThatThrownBy(() ->
                transactionService.create(me.getId(), 999999L, 1000L, LocalDate.of(2026, 12, 1), null))
                .isInstanceOf(BusinessException.class)
                .hasMessage("カテゴリーが見つかりません");
    }

    @Test
    void 金額が0以下だとBusinessException() {
        assertThatThrownBy(() ->
                transactionService.create(me.getId(), myCategory.getId(), 0L, LocalDate.of(2026, 12, 1), null))
                .isInstanceOf(BusinessException.class)
                .hasMessage("金額は正の数で入力してください");
    }

    @Test
    void 存在しない記録を取得するとBusinessException() {
        assertThatThrownBy(() -> transactionService.getOwned(me.getId(), 999999L))
                .isInstanceOf(BusinessException.class)
                .hasMessage("記録が見つかりません");
    }

    @Test
    void 他人の記録は取得も削除もできない() {
        // 别人记了一笔账
        Transaction othersTransaction = transactionRepository.save(
                new Transaction(other.getId(), otherCategory.getId(), 500L, LocalDate.of(2026, 12, 1), null));

        // 我去取：失败
        assertThatThrownBy(() -> transactionService.getOwned(me.getId(), othersTransaction.getId()))
                .isInstanceOf(BusinessException.class);
        // 我去删：失败
        assertThatThrownBy(() -> transactionService.delete(me.getId(), othersTransaction.getId()))
                .isInstanceOf(BusinessException.class);
        // 别人的记录还在，没被删掉
        assertThat(transactionRepository.findById(othersTransaction.getId())).isPresent();
    }
}
