package com.shiguang.takeout.service;

import com.shiguang.takeout.common.BusinessException;
import com.shiguang.takeout.common.JwtUtil;
import com.shiguang.takeout.common.ResultCode;
import com.shiguang.takeout.dto.AdminLoginDTO;
import com.shiguang.takeout.dto.PasswordDTO;
import com.shiguang.takeout.entity.Employee;
import com.shiguang.takeout.mapper.EmployeeMapper;
import com.shiguang.takeout.vo.AdminLoginVO;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 管理端账号业务：登录、新增账号、改密码
 */
@Service
@RequiredArgsConstructor
public class EmployeeService {

    /** 新增账号时的默认密码 */
    private static final String DEFAULT_PASSWORD = "123456";

    /** 最多允许失败次数 */
    private static final int MAX_FAIL = 5;
    /** 锁定时间窗口：5 分钟（毫秒） */
    private static final long LOCK_WINDOW = 5 * 60 * 1000;

    /** 密码强度：至少 8 位，含大写、小写、特殊字符 */
    private static final String PASSWORD_PATTERN =
            "^(?=.*[a-z])(?=.*[A-Z])(?=.*[^a-zA-Z0-9]).{8,}$";

    /** 记录每个账号的失败情况：username -> 失败记录 */
    private final Map<String, FailRecord> failMap = new ConcurrentHashMap<>();

    /** 失败记录：次数 + 首次失败时间戳 */
    private static class FailRecord {
        int count;
        long firstTime;
    }

    private final EmployeeMapper employeeMapper;
    private final BCryptPasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    /**
     * 登录：先查锁定，再走原有四道关卡
     */
    public AdminLoginVO login(AdminLoginDTO dto) {
        String username = dto.getUsername().trim();
        FailRecord record = failMap.get(username);

        // ① 已达上限且还在 5 分钟窗口内 → 锁定，直接拒绝
        if (record != null && record.count >= MAX_FAIL
                && System.currentTimeMillis() - record.firstTime < LOCK_WINDOW) {
            throw new BusinessException("失败次数过多，账号已锁定，请 5 分钟后再试");
        }

        // ② 查账号
        Employee employee = employeeMapper.getByUsername(username);
        if (employee == null) {
            recordFail(username);
            throw new BusinessException("账号或密码错误");
        }

        // ③ 比对密码
        // ③ 比对密码
        if (!passwordEncoder.matches(dto.getPassword(), employee.getPassword())) {
            recordFail(username);
            throw new BusinessException(ResultCode.PASSWORD_ERROR);
        }


        // ④ 账号被禁用
        if (employee.getStatus() != null && employee.getStatus() == 0) {
            throw new BusinessException("该账号已被禁用，请联系管理员");
        }

        // ⑤ 登录成功：清零失败记录
        failMap.remove(username);

        // ⑥ 签发令牌
        String token = jwtUtil.createAdminToken(employee.getId(), employee.getUsername(), employee.getName());
        return new AdminLoginVO(token, employee.getId(), employee.getUsername(), employee.getName(), employee.getRole());
    }

    /** 记录一次失败；超过时间窗口就重新计数 */
    private void recordFail(String username) {
        FailRecord r = failMap.computeIfAbsent(username, k -> new FailRecord());
        long now = System.currentTimeMillis();
        if (r.firstTime == 0 || now - r.firstTime > LOCK_WINDOW) {
            r.count = 0;
            r.firstTime = now;
        }
        r.count++;
    }
    /** 校验密码强度：至少 8 位，含大写、小写、特殊字符 */
    private void validatePassword(String raw) {
        if (!StringUtils.hasText(raw)) {
            throw new BusinessException("密码不能为空");
        }
        if (!raw.matches(PASSWORD_PATTERN)) {
            throw new BusinessException("密码需至少 8 位，且包含大写字母、小写字母和特殊字符");
        }
    }
    /** 查当前登录人。返回前把密码哈希抹掉，避免跟着响应泄露出去 */
    public Employee getById(Long id) {
        Employee e = employeeMapper.getById(id);
        if (e != null) {
            e.setPassword(null);
        }
        return e;
    }

    /**
     * 新增账号（管理端的「注册」）
     */
    public void save(Employee employee) {
        if (!StringUtils.hasText(employee.getUsername())) {
            throw new BusinessException("请输入登录账号");
        }
        if (!StringUtils.hasText(employee.getName())) {
            throw new BusinessException("请输入姓名");
        }
        if (employeeMapper.countByUsername(employee.getUsername().trim(), null) > 0) {
            throw new BusinessException("账号已存在，请更换");
        }

        String raw = StringUtils.hasText(employee.getPassword()) ? employee.getPassword() : DEFAULT_PASSWORD;
// 自定义密码要过强度校验；默认演示密码不强制
        if (StringUtils.hasText(employee.getPassword())) {
            validatePassword(raw);
        }

        employee.setUsername(employee.getUsername().trim());
        employee.setPassword(passwordEncoder.encode(raw));
        employee.setRole(StringUtils.hasText(employee.getRole()) ? employee.getRole() : "EMPLOYEE");
        employee.setStatus(employee.getStatus() == null ? 1 : employee.getStatus());

        employeeMapper.insert(employee);
    }

    /**
     * 修改密码
     */
    public void changePassword(Long id, PasswordDTO dto) {
        Employee employee = employeeMapper.getById(id);
        if (employee == null) {
            throw new BusinessException("账号不存在");
        }
        if (!passwordEncoder.matches(dto.getOldPassword(), employee.getPassword())) {
            throw new BusinessException("原密码不正确");
        }

        validatePassword(dto.getNewPassword());

        Employee update = new Employee();
        update.setId(id);
        update.setPassword(passwordEncoder.encode(dto.getNewPassword()));
        employeeMapper.update(update);
    }
}
