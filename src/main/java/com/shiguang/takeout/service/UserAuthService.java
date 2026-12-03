package com.shiguang.takeout.service;

import com.shiguang.takeout.common.BusinessException;
import com.shiguang.takeout.common.JwtUtil;
import com.shiguang.takeout.dto.UserLoginDTO;
import com.shiguang.takeout.entity.User;
import com.shiguang.takeout.mapper.UserMapper;
import com.shiguang.takeout.vo.UserLoginVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 用户端登录：手机号 + 短信验证码
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserAuthService {

    private final UserMapper userMapper;
    private final JwtUtil jwtUtil;

    /** 演示用内存缓存：手机号 -> 验证码（真实项目换成 Redis，并设 5 分钟过期） */
    private final Map<String, String> codeCache = new ConcurrentHashMap<>();

    /**
     * 发送验证码：生成 6 位随机数，存缓存并打印到控制台（代替发短信），不返回前端
     */
    public void sendCode(String phone) {
        if (phone == null || !phone.matches("^1[3-9]\\d{9}$")) {
            throw new BusinessException("手机号格式不正确");
        }
        // nextInt(1000000) 生成 0~999999，%06d 不足 6 位前面补 0
        String code = String.format("%06d", new Random().nextInt(1000000));
        codeCache.put(phone, code);
        // 代替发短信：只打到控制台，前端响应里看不到
        log.info("【演示】手机号 {} 的验证码：{}", phone, code);
    }

    /**
     * 登录 / 注册
     */
    public UserLoginVO login(UserLoginDTO dto) {
        // ① 从缓存取本次验证码比对
        String savedCode = codeCache.get(dto.getPhone());
        if (savedCode == null || !savedCode.equals(dto.getCode())) {
            throw new BusinessException("验证码不正确");
        }
        // 校验通过后删除，防止同一个验证码被重复使用
        codeCache.remove(dto.getPhone());

        // ② 按手机号查人
        User user = userMapper.getByPhone(dto.getPhone());
        boolean isNew = false;

        // ③ 查不到 —— 这就是新用户，就地完成注册
        if (user == null) {
            user = new User();
            user.setPhone(dto.getPhone());
            user.setName("食光用户" + dto.getPhone().substring(7));
            userMapper.insert(user);
            isNew = true;
        }

        // ④ 签发用户端令牌
        String token = jwtUtil.createUserToken(user.getId());
        return new UserLoginVO(token, user.getId(), user.getPhone(), user.getName(), isNew);
    }

    public User getById(Long id) {
        return userMapper.getById(id);
    }
}
