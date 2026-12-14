package com.example.kakeibo.common;

import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * 全局异常处理：所有 Controller 共用的"兜底"处理。
 *
 * <p>@ControllerAdvice 贴在类上，是在告诉 Spring：
 * "这个类里的 @ExceptionHandler 方法，对所有 Controller 都生效"。</p>
 *
 * <p>工作流程（以"打开别人的记录"为例）：</p>
 * <ol>
 *   <li>浏览器访问 GET /transactions/999/edit</li>
 *   <li>Service 发现这条记录不存在，抛出 BusinessException("記録が見つかりません")</li>
 *   <li>Controller 没有 try-catch，异常继续往外抛</li>
 *   <li>Spring 发现这里有专门处理 BusinessException 的方法，就调用下面的 handleBusinessException</li>
 *   <li>用户被带回一览页，页面上方显示红色提示，而不是 500 错误页面</li>
 * </ol>
 */
@ControllerAdvice
public class GlobalExceptionHandler {

    /**
     * 处理业务异常：跳回记账一览页，并把错误提示带过去。
     *
     * @param e                  抛出来的业务异常，e.getMessage() 就是给用户看的提示
     * @param redirectAttributes 重定向时用来"捎带"数据的工具
     * @return 重定向到一览页
     */
    @ExceptionHandler(BusinessException.class)
    public String handleBusinessException(BusinessException e, RedirectAttributes redirectAttributes) {
        // addFlashAttribute：把数据暂存起来，重定向后的下一个页面能取到一次，之后自动删除。
        // 所以刷新一览页时，提示会消失，不会一直挂在那里。
        // 一览页（list.html）里用 ${errorMessage} 取出来显示。
        redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        return "redirect:/transactions";
    }
}
