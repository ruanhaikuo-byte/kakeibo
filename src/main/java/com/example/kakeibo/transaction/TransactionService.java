package com.example.kakeibo.transaction;

import com.example.kakeibo.category.Category;
import com.example.kakeibo.category.CategoryRepository;
import com.example.kakeibo.common.BusinessException;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

// @Service 贴在类的正上方，是在告诉 Spring：
// "这个类是一个业务处理类，请你在项目启动的时候，
//  自动帮我创建一个它的实例，并且托管起来"
// 这样以后别的类（比如 Controller）需要用到 TransactionService 的时候，
// 不用自己 new 一个出来，Spring 会自动把现成的实例塞给它
//
// 关于错误处理：
// 这里遇到"用户操作不合规"的情况，统一抛 BusinessException（我们自己定义的业务异常）。
// 它的 message 是给用户看的日语提示，Controller / GlobalExceptionHandler 会把它显示在页面上，
// 用户就不会看到 500 错误页面了。
@Service
public class TransactionService {
    // 声明一个字段，类型是 TransactionRepository
    // private 表示这个字段只能在 TransactionService 内部使用，外面访问不到
    // final 表示这个字段一旦被赋值，以后就不能再改指向别的对象
    private final TransactionRepository transactionRepository;
    private final CategoryRepository categoryRepository;

    public TransactionService(TransactionRepository transactionRepository, CategoryRepository categoryRepository) {
        this.transactionRepository = transactionRepository;
        this.categoryRepository = categoryRepository;
    }

    // 新增一笔记账
    public void create(Long userId, Long categoryId, Long amount, LocalDate transactionDate, String memo) {
        // ① 判断金额是否合法（表单校验已经挡过一次，这里再保险一次）
        if (amount == null || amount <= 0) {
            throw new BusinessException("金額は正の数で入力してください");
        }

        // ② 检查分类：存在吗？是当前用户的吗？（具体逻辑见下面的 checkCategoryOwned）
        checkCategoryOwned(userId, categoryId);

        // ③ 将获取到的值都保存到 Transaction 实体类，存进数据库
        Transaction transaction = new Transaction(userId, categoryId, amount, transactionDate, memo);
        transactionRepository.save(transaction);
    }

    // 修改一笔已有的记账
    public void update(Long userId, Long transactionId, Long categoryId, Long amount, LocalDate transactionDate, String memo) {
        // ① 找出这一笔，并确认是当前用户的（getOwned 里已经检查好了）
        Transaction transaction = getOwned(userId, transactionId);

        // ② 检查新的分类：存在吗？是当前用户的吗？
        checkCategoryOwned(userId, categoryId);

        // ③ 把新值放进去（放进谁就 set 谁）
        transaction.setCategoryId(categoryId);
        transaction.setAmount(amount);
        transaction.setTransactionDate(transactionDate);
        transaction.setMemo(memo);

        // ④ 存回数据库
        transactionRepository.save(transaction);
    }

    // 删除一笔记账
    public void delete(Long userId, Long transactionId) {
        // ① 找出这一笔，并确认是当前用户的（不存在、不是自己的，getOwned 都会抛异常）
        Transaction transaction = getOwned(userId, transactionId);
        // ② 删除
        transactionRepository.delete(transaction);
    }

    // 查询某个用户的全部记账，按日期从新到旧
    // 参数 userId：当前登录用户的 id
    // 返回值 List<Transaction>：这个用户的记账列表（没有记账就是空列表，不是 null）
    public List<Transaction> findAllByUser(Long userId) {
        // 直接调用 Repository 里已经写好的方法
        return transactionRepository.findByUserIdOrderByTransactionDateDesc(userId);
    }

    // 取出一条"属于该用户"的记账（编辑、删除都会用到）
    // 方法名 getOwned：owned 是"拥有的"，意思是"取出（当前用户）拥有的那一条"
    // 参数 userId：当前登录用户的 id
    // 参数 transactionId：要取的记账的 id（来自网址里的 5、6 这样的数字）
    public Transaction getOwned(Long userId, Long transactionId) {
        // 第 1 步：按 id 查。结果装在 Optional 里（一个盒子，里面可能有、也可能没有）
        Optional<Transaction> optional = transactionRepository.findById(transactionId);
        // 第 2 步：盒子是空的，说明这条记录不存在
        if (optional.isEmpty()) {
            throw new BusinessException("記録が見つかりません");
        }
        // 第 3 步：盒子里有东西，取出来
        Transaction transaction = optional.get();
        // 第 4 步：归属检查。记录里的 userId 必须等于当前用户的 id
        // Long 是对象，比较要用 equals，不能用 ==
        // 别人的记录也提示"見つかりません"：不告诉对方"这条记录存在，只是不属于你"，更安全
        if (!transaction.getUserId().equals(userId)) {
            throw new BusinessException("記録が見つかりません");
        }
        // 第 5 步：两道检查都通过，返回这条记录
        return transaction;
    }

    // 辅助方法：检查分类"存在"并且"属于当前用户"，不满足就抛 BusinessException
    // 新增和编辑都要做同样的检查，所以提取成一个方法，避免写两遍
    private void checkCategoryOwned(Long userId, Long categoryId) {
        // 第 1 步：用 categoryId 去数据库查这个分类
        Optional<Category> optional = categoryRepository.findById(categoryId);
        // 第 2 步：查不到，说明分类不存在
        if (optional.isEmpty()) {
            throw new BusinessException("カテゴリーが見つかりません");
        }
        // 第 3 步：查到了，再确认这个分类是不是当前登录用户的
        // 对不上，说明有人想借用别人的分类（比如篡改了表单里的 categoryId）
        if (!optional.get().getUserId().equals(userId)) {
            throw new BusinessException("不正なカテゴリーです");
        }
    }
}
