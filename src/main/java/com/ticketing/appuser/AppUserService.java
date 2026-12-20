package com.ticketing.appuser;

import com.ticketing.common.DuplicateLoginIdException;
import com.ticketing.common.InvalidCredentialsException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AppUserService {
    private final AppUserRepository repository;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    private final JwtProvider jwtProvider;

    public AppUserService(AppUserRepository repository, JwtProvider jwtProvider) {
        this.repository = repository;
        this.jwtProvider = jwtProvider;
    }

    /** 아이디/비밀번호 검증 후 JWT 발급. 어느 쪽이 틀렸는지는 알려주지 않는다. */
    @Transactional(readOnly = true)
    public String login(String loginId, String rawPassword) {
        AppUser user = repository.findByLoginId(loginId).orElseThrow(InvalidCredentialsException::new);
        if (!encoder.matches(rawPassword, user.getPassword())) {
            throw new InvalidCredentialsException();
        }
        return jwtProvider.create(user.getId(), user.getLoginId());
    }

    @Transactional
    public AppUser signup(String loginId, String rawPassword) {
        if (repository.existsByLoginId(loginId)) {
            throw new DuplicateLoginIdException(loginId);
        }
        return repository.save(new AppUser(loginId, encoder.encode(rawPassword)));
    }
}
