package com.example.kakeibo.transaction;

import com.example.kakeibo.category.Category;
import com.example.kakeibo.category.CategoryRepository;
import com.example.kakeibo.category.CategoryType;
import com.example.kakeibo.user.User;
import com.example.kakeibo.user.UserRepository;

/**
 * 测试用的小工具：快速往数据库里塞"用户"和"分类"。
 * 多个测试类都要准备同样的数据，放在这里避免重复。
 */
class TestData {

    // 新建一个用户并保存（密码随便写，测试里不登录验证密码）
    static User createUser(UserRepository userRepository, String email) {
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash("dummy-hash");
        return userRepository.save(user);
    }

    // 给指定用户新建一个支出分类并保存
    static Category createCategory(CategoryRepository categoryRepository, Long userId, String name) {
        Category category = new Category();
        category.setUserId(userId);
        category.setName(name);
        category.setType(CategoryType.EXPENSE);
        category.setSortOrder(0);
        return categoryRepository.save(category);
    }
}
