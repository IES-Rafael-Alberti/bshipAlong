package es.daw2a.bshipalong.repository;

import es.daw2a.bshipalong.domain.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;
import java.util.Optional;
import java.util.List;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {
    Optional<AppUser> findByUsername(String username);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Transactional
    @Query("update AppUser u set u.avatarPath = :path where u.id = :id and u.active = true")
    int updateAvatarForActiveUser(@Param("id") Long id, @Param("path") String path);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Transactional
    @Query("update AppUser u set u.active = false where u.id = :id and u.active = true")
    int deactivateActiveUser(@Param("id") Long id);

    // Los roles son LAZY y el filtro de seguridad consulta fuera de una
    // transacción: el join fetch carga el catálogo en la misma consulta.
    @Query("""
            select u from AppUser u
            left join fetch u.roles
            where u.username = :username
            """)
    Optional<AppUser> findWithRolesByUsername(@Param("username") String username);

    @Query("select distinct u from AppUser u left join fetch u.roles order by u.username, u.id")
    List<AppUser> findAllWithRoles();
}
