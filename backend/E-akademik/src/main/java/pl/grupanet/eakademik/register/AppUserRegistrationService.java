package pl.grupanet.eakademik.register;

import lombok.NonNull;
import org.commons.DormitoryId;
import org.commons.Name;
import org.commons.RoomNumber;
import org.commons.users.ResidentId;
import org.commons.users.StaffId;
import org.springframework.transaction.annotation.Transactional;
import pl.grupanet.eakademik.authentication.AuthService;
import pl.grupanet.eakademik.authentication.Email;
import pl.grupanet.eakademik.authentication.Password;
import pl.grupanet.eakademik.user.UserProfileRepository;
import pl.grupanet.eakademik.user.dto.ResidentDto;
import pl.grupanet.eakademik.user.dto.StaffDto;

class AppUserRegistrationService implements UserRegistrationService {

    private final UserProfileRepository userProfileRepository;
    private final AuthService authService;

    public AppUserRegistrationService(UserProfileRepository userProfileRepository, AuthService authService) {
        this.userProfileRepository = userProfileRepository;
        this.authService = authService;
    }

    @Override
    @Transactional
    public void registerResident(@NonNull Email email, @NonNull Password password, @NonNull Name name, @NonNull Name surname, @NonNull DormitoryId dormitoryId, @NonNull RoomNumber roomNumber) {
        ResidentId id = authService.registerResident(email, password);

        ResidentDto dto = new ResidentDto(id, name, surname, dormitoryId, roomNumber);

        userProfileRepository.registerResident(dto);
    }

    @Override
    @Transactional
    public void registerStaff(@NonNull Email email, @NonNull Password password, @NonNull Name name, @NonNull Name surname, @NonNull DormitoryId dormitoryId) {
        StaffId id = authService.registerStaff(email, password);

        StaffDto dto = new StaffDto(id, name, surname, dormitoryId);

        userProfileRepository.registerStaff(dto);
    }
}
