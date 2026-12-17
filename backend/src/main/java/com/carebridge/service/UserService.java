package com.carebridge.service;

import com.carebridge.dto.LoginRequest;
import com.carebridge.dto.UserProfileUpdateRequest;
import com.carebridge.dto.UserRegisterRequest;
import com.carebridge.dto.UserResponse;
import com.carebridge.exception.BadRequestException;
import com.carebridge.exception.ResourceNotFoundException;
import com.carebridge.exception.UnauthorizedException;
import com.carebridge.model.Driver;
import com.carebridge.model.ServiceProvider;
import com.carebridge.model.User;
import com.carebridge.model.enums.ProviderAvailability;
import com.carebridge.model.enums.ProviderType;
import com.carebridge.model.enums.TravelVehicleType;
import com.carebridge.model.enums.UserRole;
import com.carebridge.model.enums.VerificationStatus;
import com.carebridge.repository.DriverRepository;
import com.carebridge.repository.ServiceProviderRepository;
import com.carebridge.repository.UserRepository;
import com.carebridge.util.PasswordUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * Handles user registration, authentication, profile management, and location updates.
 */
@Service
public class UserService {

    private final UserRepository userRepository;
    private final ServiceProviderRepository providerRepository;
    private final DriverRepository driverRepository;

    public UserService(
            UserRepository userRepository,
            ServiceProviderRepository providerRepository,
            DriverRepository driverRepository
    ) {
        this.userRepository = userRepository;
        this.providerRepository = providerRepository;
        this.driverRepository = driverRepository;
    }

    @Transactional
    public UserResponse register(UserRegisterRequest request) {
        if (userRepository.existsByEmailIgnoreCase(request.getEmail())) {
            throw new BadRequestException("An account with this email already exists.");
        }

        User user = new User();
        user.setName(request.getName().trim());
        user.setEmail(request.getEmail().trim().toLowerCase());
        user.setPhone(request.getPhone().trim());
        user.setPassword(PasswordUtils.hashPassword(request.getPassword()));
        user.setAddress(request.getAddress() != null && !request.getAddress().isBlank()
                ? request.getAddress()
                : "Warangal, Telangana, India");
        user.setLatitude(request.getLatitude() != null ? request.getLatitude() : 17.9689);
        user.setLongitude(request.getLongitude() != null ? request.getLongitude() : 79.5941);
        user.setRole(request.getRole() != null ? request.getRole() : UserRole.USER);

        User savedUser = userRepository.save(user);
        Long providerId = null;
        Long driverId = null;

        // If user registers as a service provider, automatically provision a provider profile
        if (savedUser.getRole() == UserRole.PROVIDER) {
            ServiceProvider provider = new ServiceProvider();
            provider.setUserId(savedUser.getId());
            provider.setName(savedUser.getName());
            provider.setPhone(savedUser.getPhone());
            provider.setEmail(savedUser.getEmail());
            provider.setProviderType(parseProviderType(request.getProviderType()));
            provider.setServiceCategory(
                    request.getServiceCategory() != null && !request.getServiceCategory().isBlank()
                            ? request.getServiceCategory().trim()
                            : "General Assistance"
            );
            provider.setExperience(request.getExperience() != null ? request.getExperience() : 1);
            provider.setArea("Warangal");
            provider.setLocation(
                    savedUser.getAddress() != null && !savedUser.getAddress().isBlank()
                            ? savedUser.getAddress()
                            : "Warangal, Telangana, India"
            );
            provider.setLatitude(savedUser.getLatitude());
            provider.setLongitude(savedUser.getLongitude());
            provider.setAvailability(ProviderAvailability.ONLINE);
            provider.setRating(4.6);
            provider.setVerificationStatus(VerificationStatus.VERIFIED);
            provider.setCharges(request.getCharges() != null ? request.getCharges() : 300.0);

            providerId = providerRepository.save(provider).getId();
        } else if (savedUser.getRole() == UserRole.DRIVER) {
            Driver driver = new Driver();
            driver.setUserId(savedUser.getId());
            driver.setName(savedUser.getName());
            driver.setEmail(savedUser.getEmail());
            driver.setPassword(savedUser.getPassword());
            driver.setRole(UserRole.DRIVER);
            driver.setPhone(savedUser.getPhone());
            driver.setVehicleType(parseVehicleType(request.getVehicleType()));
            driver.setVehicleNumber(
                    request.getVehicleNumber() != null && !request.getVehicleNumber().isBlank()
                            ? request.getVehicleNumber().trim().toUpperCase()
                            : "TS 09 AB 1234"
            );
            String location = savedUser.getAddress() != null && !savedUser.getAddress().isBlank()
                    ? savedUser.getAddress()
                    : "Warangal";
            driver.setArea(location);
            driver.setLocation(location);
            driver.setAddress(location);
            driver.setLatitude(savedUser.getLatitude());
            driver.setLongitude(savedUser.getLongitude());
            driver.setAvailability(ProviderAvailability.ONLINE);
            driver.setRating(4.8);

            driverId = driverRepository.save(driver).getId();
        }

        return UserResponse.fromEntity(savedUser, providerId, driverId);
    }

    public UserResponse login(LoginRequest request) {
        String email = request.getEmail().trim();
        Optional<User> userOpt = userRepository.findByEmailIgnoreCase(email);

        if (userOpt.isPresent()) {
            User user = userOpt.get();
            if (!PasswordUtils.matches(request.getPassword(), user.getPassword())) {
                throw new UnauthorizedException("Invalid email or password.");
            }

            Long providerId = providerRepository.findByUserId(user.getId())
                    .map(ServiceProvider::getId)
                    .orElse(null);
            Long driverId = driverRepository.findByUserId(user.getId())
                    .map(Driver::getId)
                    .orElseGet(() -> driverRepository.findByEmailIgnoreCase(user.getEmail())
                            .map(Driver::getId)
                            .orElse(null));

            return UserResponse.fromEntity(user, providerId, driverId);
        }

        Driver driver = driverRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new UnauthorizedException("Invalid email or password."));

        if (driver.getPassword() == null || !PasswordUtils.matches(request.getPassword(), driver.getPassword())) {
            throw new UnauthorizedException("Invalid email or password.");
        }

        UserResponse dto = new UserResponse();
        dto.setId(driver.getUserId() != null ? driver.getUserId() : driver.getId());
        dto.setName(driver.getName());
        dto.setEmail(driver.getEmail());
        dto.setPhone(driver.getPhone());
        dto.setAddress(driver.getAddress() != null ? driver.getAddress() : driver.getLocation());
        dto.setLatitude(driver.getLatitude());
        dto.setLongitude(driver.getLongitude());
        dto.setRole(driver.getRole() != null ? driver.getRole() : UserRole.DRIVER);
        dto.setDriverId(driver.getId());
        return dto;
    }

    public UserResponse getProfile(Long userId) {
        User user = findUserEntity(userId);
        Long providerId = providerRepository.findByUserId(user.getId())
                .map(ServiceProvider::getId)
                .orElse(null);
        Long driverId = driverRepository.findByUserId(user.getId())
                .map(Driver::getId)
                .orElse(null);
        return UserResponse.fromEntity(user, providerId, driverId);
    }

    @Transactional
    public UserResponse updateProfile(Long userId, UserProfileUpdateRequest request) {
        User user = findUserEntity(userId);

        if (request.getName() != null && !request.getName().isBlank()) {
            user.setName(request.getName().trim());
        }
        if (request.getPhone() != null && !request.getPhone().isBlank()) {
            user.setPhone(request.getPhone().trim());
        }
        if (request.getAddress() != null) {
            user.setAddress(request.getAddress().trim());
        }
        if (request.getLatitude() != null) {
            user.setLatitude(request.getLatitude());
        }
        if (request.getLongitude() != null) {
            user.setLongitude(request.getLongitude());
        }

        User updated = userRepository.save(user);
        Long providerId = providerRepository.findByUserId(updated.getId())
                .map(ServiceProvider::getId)
                .orElse(null);
        Long driverId = driverRepository.findByUserId(updated.getId())
                .map(Driver::getId)
                .orElse(null);
        return UserResponse.fromEntity(updated, providerId, driverId);
    }

    public User findUserEntity(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with ID: " + userId));
    }

    private ProviderType parseProviderType(String type) {
        if (type == null || type.isBlank()) {
            return ProviderType.HOME_TECHNICIAN;
        }
        try {
            return ProviderType.valueOf(type.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return ProviderType.HOME_TECHNICIAN;
        }
    }

    private TravelVehicleType parseVehicleType(String type) {
        if (type == null || type.isBlank()) {
            return TravelVehicleType.CAB;
        }
        try {
            return TravelVehicleType.valueOf(type.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return TravelVehicleType.CAB;
        }
    }
}
