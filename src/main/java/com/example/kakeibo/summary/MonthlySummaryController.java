package com.example.kakeibo.summary;

import com.example.kakeibo.user.User;
import com.example.kakeibo.user.UserRepository;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

// 月度统计页的 Controller
// 访问地址：
//   /summary               → 显示本月
//   /summary?month=2026-11 → 显示 2026 年 11 月
@Controller
public class MonthlySummaryController {

    // 这个应用面向日本用户，"本月"按日本时间判断
    // （不指定的话会用服务器所在地的时间，月底月初可能差一天）
    private static final ZoneId JAPAN = ZoneId.of("Asia/Tokyo");

    private final MonthlySummaryService monthlySummaryService;
    private final UserRepository userRepository;

    public MonthlySummaryController(MonthlySummaryService monthlySummaryService,
                                    UserRepository userRepository) {
        this.monthlySummaryService = monthlySummaryService;
        this.userRepository = userRepository;
    }

    // @RequestParam：从网址的 ?month=2026-11 里取出 month 的值
    //   required = false：可以不带这个参数，不带的时候 month 是 null
    // @DateTimeFormat(pattern = "yyyy-MM")：告诉 Spring 把 "2026-11" 这样的文字
    //   转换成 YearMonth 类型。格式不对（比如 ?month=abc）会返回 400 错误
    @GetMapping("/summary")
    public String show(@RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth month,
                       Authentication authentication,
                       Model model) {

        // 第 1 步：没指定月份时，默认显示本月
        if (month == null) {
            month = YearMonth.now(JAPAN);
        }

        // 第 2 步：取出当前登录用户的 id
        Long userId = getCurrentUserId(authentication);

        // 第 3 步：让 Service 算出这个月的统计结果
        MonthlySummary summary = monthlySummaryService.summarize(userId, month);

        // 第 4 步：准备饼图要用的两个列表
        // Chart.js 要求"标签"和"数值"分成两个数组，并且一一对应：
        //   labels = ["食費", "交通費"]
        //   values = [32000,  8000]
        List<String> chartLabels = new ArrayList<>();
        List<Long> chartValues = new ArrayList<>();
        for (CategoryTotal c : summary.getExpenseByCategory()) {
            chartLabels.add(c.getCategoryName());
            chartValues.add(c.getAmount());
        }

        // 第 5 步：把数据放进 Model，页面里用 ${名字} 取
        model.addAttribute("summary", summary);
        model.addAttribute("chartLabels", chartLabels);
        model.addAttribute("chartValues", chartValues);
        // 上个月 / 下个月，给"前月""翌月"按钮用
        // minusMonths / plusMonths 会自动跨年：2026-01 的上个月是 2025-12
        model.addAttribute("prevMonth", month.minusMonths(1));
        model.addAttribute("nextMonth", month.plusMonths(1));

        // 第 6 步：对应 templates/summary/monthly.html
        return "summary/monthly";
    }

    // 取出当前登录用户的 id（和 TransactionController 里的写法一样）
    // 登录名就是邮箱，用邮箱去数据库查出用户
    private Long getCurrentUserId(Authentication authentication) {
        String email = authentication.getName();
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalStateException("ログインユーザーが見つかりません"));
        return user.getId();
    }
}
