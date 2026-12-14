package com.example.kakeibo.category;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    // 取出某个用户的全部分类，按排序号从小到大
    List<Category> findByUserIdOrderBySortOrder(Long userId);

    // ===== 下面两个方法用于"同名检查" =====
    // Spring Data JPA 会根据方法名自动生成 SQL，不用自己写。
    // 例如 existsByUserIdAndNameAndType 会变成：
    //   SELECT ... WHERE user_id = ? AND name = ? AND type = ?
    // 只要查到一条就返回 true

    // 新增时用：这个用户是否已经有"同名、同类型"的分类
    boolean existsByUserIdAndNameAndType(Long userId, String name, CategoryType type);

    // 编辑时用：除了自己（IdNot = id 不等于）以外，是否还有同名、同类型的分类
    // 为什么要排除自己？因为只改了别的地方、名字没变时，自己和自己"同名"是正常的
    boolean existsByUserIdAndNameAndTypeAndIdNot(Long userId, String name, CategoryType type, Long id);
}
