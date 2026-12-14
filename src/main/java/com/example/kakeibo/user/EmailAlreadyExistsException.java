package com.example.kakeibo.user;

import com.example.kakeibo.common.BusinessException;

// 邮箱已被注册时抛出的异常
// 继承 BusinessException：它也是"可以直接显示给用户看"的业务错误
public class EmailAlreadyExistsException extends BusinessException {
    public EmailAlreadyExistsException(String message) {
        super(message);
    }
}