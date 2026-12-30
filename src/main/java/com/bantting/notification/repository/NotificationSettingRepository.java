package com.bantting.notification.repository;

import com.bantting.notification.model.NotificationSetting;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationSettingRepository extends JpaRepository<NotificationSetting, NotificationSetting.Key> {

    List<NotificationSetting> findByIdMemberId(Long memberId);
}
