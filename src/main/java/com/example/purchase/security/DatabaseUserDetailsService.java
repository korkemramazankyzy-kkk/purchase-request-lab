
package com.example.purchase.security;

import com.example.purchase.client.AppUserJdbcRepository;
import com.example.purchase.domain.AppUser;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class DatabaseUserDetailsService implements UserDetailsService {

    private final AppUserJdbcRepository userRepository;

    public DatabaseUserDetailsService(AppUserJdbcRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String username)
            throws UsernameNotFoundException {

        AppUser appUser = userRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException(
                        "User not found: " + username
                ));

        return User.builder()
                .username(appUser.username())
                .password(appUser.password())
                .roles(appUser.role())
                .build();
    }
}
