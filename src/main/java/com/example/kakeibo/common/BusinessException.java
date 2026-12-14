package com.example.kakeibo.common;

/**
 * 业务异常：表示"用户的操作不符合业务规则"，错误信息可以直接给用户看。
 *
 * <p>为什么不直接用 IllegalArgumentException？</p>
 * <ul>
 *   <li>IllegalArgumentException 是 Java 自带的通用异常，Spring 框架、各种库内部也会抛它。
 *       如果我们统一拦截它，可能会把"程序 bug"误当成"用户操作错误"展示出去。</li>
 *   <li>自己定义一个 BusinessException，含义就很明确：
 *       只要抛的是它，就说明 message 是写给用户看的日语提示，可以放心显示在页面上。</li>
 * </ul>
 *
 * <p>继承 RuntimeException（运行时异常）的好处：
 * 方法签名上不需要写 throws，调用方也不强制 try-catch，用起来简洁。</p>
 *
 * <p>谁来处理它？</p>
 * <ul>
 *   <li>表单提交（新增、编辑、注册）：Controller 自己 try-catch，把错误显示在表单上方。</li>
 *   <li>其他地方（打开编辑页、删除）：交给 {@link GlobalExceptionHandler} 统一处理，
 *       跳回一览页并显示提示，而不是出现 500 错误页面。</li>
 * </ul>
 */
public class BusinessException extends RuntimeException {

    /**
     * @param message 显示给用户的错误提示（日语）
     */
    public BusinessException(String message) {
        super(message);
    }
}
