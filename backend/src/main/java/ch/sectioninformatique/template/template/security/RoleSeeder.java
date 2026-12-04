package ch.sectioninformatique.template.template.security;

import org.springframework.context.ApplicationListener;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.stereotype.Component;
import org.springframework.lang.NonNull;

import lombok.extern.slf4j.Slf4j;

import java.util.Optional;

/**
 * Seeder class for initializing the database with the default <b>local</b> roles.
 * This class implements ApplicationListener to execute the seeding process
 * when the application context is refreshed. It creates every local role declared
 * by the application's {@link RoleDefinitions} that does not already exist in the database. The {@link MainRoleEnum main
 * roles} are owned by spring-auth and are never seeded here.
 */
@Slf4j
@Component
public class RoleSeeder implements ApplicationListener<ContextRefreshedEvent> {

    /** Repository for role data access */
    private final RoleRepository roleRepository;

    /** The application's role definitions, which declare the local roles */
    private final RoleDefinitions roleDefinitions;

    /**
     * Constructs a new RoleSeeder with the required dependencies.
     *
     * @param roleRepository  Repository for role data access
     * @param roleDefinitions The application's role definitions
     */
    public RoleSeeder(RoleRepository roleRepository, RoleDefinitions roleDefinitions) {
        this.roleRepository = roleRepository;
        this.roleDefinitions = roleDefinitions;
    }

    /**
     * Handles the application context refresh event by loading roles.
     * This method is called by Spring when the application context is refreshed.
     *
     * @param contextRefreshedEvent The event indicating that the application context has been refreshed
     */
    @Override
    public void onApplicationEvent(@NonNull ContextRefreshedEvent contextRefreshedEvent) {
        this.loadRoles();
    }

    /**
     * Loads the default local roles into the database.
     * Creates every {@link LocalRole} (e.g. LOCAL_MANAGER) that does not already
     * exist, using the description carried by the local role.
     */
    private void loadRoles() {
        for (LocalRole localRole : roleDefinitions.localRoles()) {
            Optional<Role> optionalRole = roleRepository.findByName(localRole.name());
            optionalRole.ifPresentOrElse(
                    role -> log.debug("Local role {} already exists", role.getName()),
                    () -> {
                        Role roleToCreate = new Role();
                        roleToCreate.setName(localRole.name());
                        roleToCreate.setDescription(localRole.getDescription());
                        roleRepository.save(roleToCreate);
                        log.info("Created local role {}", localRole.name());
                    });
        }
    }
}
