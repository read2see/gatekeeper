package com.ga.gatekeeper.security;

import com.ga.gatekeeper.model.User;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public class GatekeeperUserDetails implements UserDetails {

    private final User user;
    private final List<GrantedAuthority> authorities;

    public GatekeeperUserDetails(User user, Collection<String> platformRoleCodes) {
        this.user = user;
        this.authorities = platformRoleCodes.stream().<GrantedAuthority>map(code -> new SimpleGrantedAuthority("ROLE_" + code))
                .toList();
    }

    public User getUser() {
        return user;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getPassword() {
        return user.getPassword();
    }

    @Override
    public String getUsername() {
        return user.getEmail();
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return user.isActive() && user.getDeletedAt() == null;
    }
}
