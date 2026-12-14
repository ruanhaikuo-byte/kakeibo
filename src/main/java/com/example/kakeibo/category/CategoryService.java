package com.example.kakeibo.category;

import com.example.kakeibo.transaction.TransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// 分类管理的业务处理类
// 规则都集中写在这里，Controller 只负责"接收请求 → 调用这里 → 决定显示哪个页面"
//
// 这里出现的所有"不允许的操作"，都会抛出 IllegalArgumentException，
// 消息用日语写好，Controller 接住之后直接显示给用户看
@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;
    // 删除分类前要确认"有没有记账在用它"，所以也需要记账的 Repository
    private final TransactionRepository transactionRepository;

    public CategoryService(CategoryRepository categoryRepository,
                           TransactionRepository transactionRepository) {
        this.categoryRepository = categoryRepository;
        this.transactionRepository = transactionRepository;
    }

    // ===== 查询：某个用户的全部分类（按排序号） =====
    public List<Category> findAllByUser(Long userId) {
        return categoryRepository.findByUserIdOrderBySortOrder(userId);
    }

    // ===== 查询：每个分类被多少笔记账使用 =====
    // 返回一个 Map：键是分类 id，值是使用件数。一览页用它显示"記録数"，并决定删除按钮能不能按
    // LinkedHashMap 会记住放进去的顺序（普通 HashMap 不保证顺序），这样和分类的排序保持一致
    // 说明：这里每个分类查一次数据库。分类一般只有十几个，这样写最好懂，性能也完全够用
    public Map<Long, Long> countTransactionsByCategory(Long userId) {
        Map<Long, Long> counts = new LinkedHashMap<>();
        for (Category category : findAllByUser(userId)) {
            counts.put(category.getId(), transactionRepository.countByCategoryId(category.getId()));
        }
        return counts;
    }

    // ===== 取出一个"属于该用户"的分类 =====
    // 和 TransactionService.getOwened 是同一个思路：
    //   ① 先确认这个分类存在
    //   ② 再确认它的主人就是当前登录用户（防止改网址里的 id 去动别人的分类）
    public Category getOwned(Long userId, Long categoryId) {
        Optional<Category> optional = categoryRepository.findById(categoryId);
        if (!optional.isPresent()) {
            throw new IllegalArgumentException("カテゴリーが見つかりません");
        }
        Category category = optional.get();
        // Long 是对象，比较要用 equals，不能用 ==
        if (!category.getUserId().equals(userId)) {
            throw new IllegalArgumentException("不正な操作です");
        }
        return category;
    }

    // ===== 新增分类 =====
    public Category create(Long userId, String name, CategoryType type) {
        // 第 1 步：去掉名字前后的空格（" 食費 " 和 "食費" 应该算同一个名字）
        String trimmedName = name.trim();

        // 第 2 步：同名检查。数据库里有 UNIQUE(user_id, name, type) 约束，
        // 不先检查的话，保存时会直接报数据库错误，用户看不懂。所以先自己查一遍，给出友好提示
        if (categoryRepository.existsByUserIdAndNameAndType(userId, trimmedName, type)) {
            throw new IllegalArgumentException("同じ名前のカテゴリーが既にあります");
        }

        // 第 3 步：新分类排在最后面，排序号 = 现有最大值 + 1
        int nextSortOrder = 0;
        for (Category existing : findAllByUser(userId)) {
            if (existing.getSortOrder() >= nextSortOrder) {
                nextSortOrder = existing.getSortOrder() + 1;
            }
        }

        // 第 4 步：组装实体并保存
        Category category = new Category();
        category.setUserId(userId);
        category.setName(trimmedName);
        category.setType(type);
        category.setSortOrder(nextSortOrder);
        return categoryRepository.save(category);
    }

    // ===== 修改分类名 =====
    // 注意：只能改"名字"，不能改"收入/支出"这个类型。
    // 原因：如果"食費"已经记了很多笔支出，把它改成收入，过去的记账就会一下子全变成收入，
    // 月度统计会乱掉。想换类型的话，请新建一个分类。
    public void rename(Long userId, Long categoryId, String newName) {
        // 第 1 步：取出分类，并确认是当前用户的
        Category category = getOwned(userId, categoryId);
        String trimmedName = newName.trim();

        // 第 2 步：同名检查（排除自己）
        if (categoryRepository.existsByUserIdAndNameAndTypeAndIdNot(
                userId, trimmedName, category.getType(), categoryId)) {
            throw new IllegalArgumentException("同じ名前のカテゴリーが既にあります");
        }

        // 第 3 步：改名并保存
        category.setName(trimmedName);
        categoryRepository.save(category);
    }

    // ===== 删除分类 =====
    // 规则：还有记账在用的分类，不允许删除。
    // 为什么不"连记账一起删"？因为那样会悄悄删掉用户的记录，后果太大。
    // 为什么不"把记账的分类清空"？因为每笔记账都必须有分类（category_id NOT NULL）。
    // 所以最安全的做法是：提示用户先把这些记账改到别的分类，再来删除。
    // （数据库的外键 ON DELETE RESTRICT 也会拦住，这里提前检查是为了给出看得懂的提示）
    @Transactional
    public void delete(Long userId, Long categoryId) {
        // 第 1 步：取出分类，并确认是当前用户的
        Category category = getOwned(userId, categoryId);

        // 第 2 步：数一数有多少笔记账在用它
        long usedCount = transactionRepository.countByCategoryId(categoryId);
        if (usedCount > 0) {
            throw new IllegalArgumentException(
                    "「" + category.getName() + "」は " + usedCount
                            + " 件の記録で使われているため削除できません。先に記録のカテゴリーを変更してください");
        }

        // 第 3 步：没人用了，可以删
        categoryRepository.delete(category);
    }
}
