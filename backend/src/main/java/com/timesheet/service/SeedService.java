package com.timesheet.service;

import com.timesheet.common.Jsons;
import com.timesheet.domain.ApprovalFlow;
import com.timesheet.domain.ApprovalFlowVersion;
import com.timesheet.domain.AppUser;
import com.timesheet.domain.Department;
import com.timesheet.domain.NotificationChannel;
import com.timesheet.domain.PlatformAdmin;
import com.timesheet.domain.Project;
import com.timesheet.domain.ProjectCodeSequence;
import com.timesheet.domain.ProjectManager;
import com.timesheet.domain.ProjectMember;
import com.timesheet.domain.Role;
import com.timesheet.domain.StorageConfig;
import com.timesheet.domain.StorageType;
import com.timesheet.domain.SystemSetting;
import com.timesheet.domain.Tenant;
import com.timesheet.domain.UserRole;
import com.timesheet.repo.ApprovalFlowRepository;
import com.timesheet.repo.ApprovalFlowVersionRepository;
import com.timesheet.repo.AppUserRepository;
import com.timesheet.repo.DepartmentRepository;
import com.timesheet.repo.NotificationChannelRepository;
import com.timesheet.repo.PlatformAdminRepository;
import com.timesheet.repo.ProjectCodeSequenceRepository;
import com.timesheet.repo.ProjectManagerRepository;
import com.timesheet.repo.ProjectMemberRepository;
import com.timesheet.repo.ProjectRepository;
import com.timesheet.repo.RoleRepository;
import com.timesheet.repo.StorageConfigRepository;
import com.timesheet.repo.StorageTypeRepository;
import com.timesheet.repo.SystemSettingRepository;
import com.timesheet.repo.TenantRepository;
import com.timesheet.repo.UserRoleRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Component
public class SeedService implements ApplicationRunner {
    private final TenantRepository tenants;
    private final PlatformAdminRepository admins;
    private final PasswordEncoder encoder;
    private final DepartmentRepository departments;
    private final RoleRepository roles;
    private final AppUserRepository users;
    private final UserRoleRepository userRoles;
    private final NotificationChannelRepository channels;
    private final SystemSettingRepository settings;
    private final StorageTypeRepository storageTypes;
    private final StorageConfigRepository storageConfigs;
    private final ApprovalFlowRepository flows;
    private final ApprovalFlowVersionRepository versions;
    private final ProjectRepository projects;
    private final ProjectManagerRepository managers;
    private final ProjectMemberRepository members;
    private final ProjectCodeSequenceRepository sequences;

    public SeedService(TenantRepository tenants, PlatformAdminRepository admins, PasswordEncoder encoder,
                       DepartmentRepository departments, RoleRepository roles, AppUserRepository users,
                       UserRoleRepository userRoles, NotificationChannelRepository channels, SystemSettingRepository settings,
                       StorageTypeRepository storageTypes, StorageConfigRepository storageConfigs, ApprovalFlowRepository flows,
                       ApprovalFlowVersionRepository versions, ProjectRepository projects, ProjectManagerRepository managers,
                       ProjectMemberRepository members, ProjectCodeSequenceRepository sequences) {
        this.tenants = tenants;
        this.admins = admins;
        this.encoder = encoder;
        this.departments = departments;
        this.roles = roles;
        this.users = users;
        this.userRoles = userRoles;
        this.channels = channels;
        this.settings = settings;
        this.storageTypes = storageTypes;
        this.storageConfigs = storageConfigs;
        this.flows = flows;
        this.versions = versions;
        this.projects = projects;
        this.managers = managers;
        this.members = members;
        this.sequences = sequences;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (admins.count() == 0) {
            PlatformAdmin admin = new PlatformAdmin();
            admin.setLoginName("platform");
            admin.setName("平台管理员");
            admin.setPassword(encoder.encode("Platform@123"));
            admin.setStatus("active");
            admin.setSessionVersion(1);
            admins.save(admin);
        }
        if (tenants.count() == 0) {
            seedTenant("demo", "演示租户", true);
            seedTenant("other", "另一租户", false);
        }
        for (Role role : roles.findAll()) {
            if (!"technician".equals(role.getCode())) continue;
            List<String> permissions = new java.util.ArrayList<>(Jsons.strings(role.getPermissions()));
            if (!permissions.contains("stats.view")) {
                permissions.add("stats.view");
                role.setPermissions(Jsons.write(permissions));
                roles.save(role);
            }
        }
        for (AppUser user : users.findAll()) {
            if ("admin".equals(user.getLoginName()) && (user.getWecomUserid() == null || user.getWecomUserid().isBlank())) {
                user.setWecomUserid("wecom-admin");
                users.save(user);
            }
        }
    }

    public Tenant seedTenant(String code, String name, boolean demoPeople) {
        Tenant tenant = new Tenant();
        tenant.setCode(code);
        tenant.setName(name);
        tenant.setStatus("active");
        tenants.save(tenant);
        Department root = dept(tenant.getId(), "研发部", null);
        Department child = dept(tenant.getId(), "研发一部", root);
        Role adminRole = role(tenant.getId(), "system_admin", "系统管理员", "all", PermissionService.ALL_PERMISSIONS, PermissionService.ALL_MENUS);
        Role deptRole = role(tenant.getId(), "department_head", "部门负责人", "department_and_children",
                List.of("todo.view", "timesheet.view", "approval.handle", "approval.batch", "stats.view", "export"),
                List.of("todos", "approvals", "statistics", "my-timesheets"));
        Role pmRole = role(tenant.getId(), "project_manager", "项目负责人", "managed_projects",
                List.of("todo.view", "timesheet.fill", "timesheet.view", "approval.handle", "approval.batch", "stats.view", "export"),
                List.of("todos", "timesheets", "my-timesheets", "approvals", "statistics"));
        Role techRole = role(tenant.getId(), "technician", "技术人员", "self",
                List.of("todo.view", "timesheet.fill", "timesheet.view", "stats.view", "export"),
                List.of("todos", "timesheets", "my-timesheets", "statistics"));
        role(tenant.getId(), "management", "管理层", "all",
                List.of("todo.view", "stats.view", "report.view", "dashboard.view", "export"),
                List.of("statistics", "reports", "dashboards"));

        AppUser admin = user(tenant.getId(), "admin", "系统管理员", "管理员", root.getId(), "13800000001", "wx-admin-" + code);
        admin.setWecomUserid("wecom-admin");
        users.save(admin);
        link(tenant.getId(), admin.getId(), adminRole.getId());
        if (demoPeople) {
            AppUser head = user(tenant.getId(), "liujingli", "刘经理", "刘经理", root.getId(), "13800000002", null);
            link(tenant.getId(), head.getId(), deptRole.getId());
            root.setLeaderId(head.getId());
            departments.save(root);
            AppUser pm = user(tenant.getId(), "chenchen", "陈晨", "陈晨", child.getId(), "13800000003", null);
            link(tenant.getId(), pm.getId(), pmRole.getId());
            link(tenant.getId(), pm.getId(), techRole.getId());
            AppUser tech = user(tenant.getId(), "lina", "李娜", "李娜", child.getId(), "13800000004", null);
            link(tenant.getId(), tech.getId(), techRole.getId());
            Project project = new Project();
            project.setTenantId(tenant.getId());
            project.setCode("PRJ-000001");
            project.setName("工时系统二期");
            project.setDepartmentId(child.getId());
            project.setStartDate(LocalDate.of(2026, 1, 5));
            project.setEndDate(LocalDate.of(2026, 6, 30));
            project.setStatus("active");
            project.setCreatedBy(admin.getId());
            project.setUpdatedBy(admin.getId());
            projects.save(project);
            bindManager(tenant.getId(), project.getId(), pm.getId());
            bindMember(tenant.getId(), project.getId(), pm.getId());
            bindMember(tenant.getId(), project.getId(), tech.getId());
            ProjectCodeSequence seq = new ProjectCodeSequence();
            seq.setTenantId(tenant.getId());
            seq.setNextValue(2L);
            sequences.save(seq);
        } else {
            admin.setName("另一租户管理员");
            users.save(admin);
            ProjectCodeSequence seq = new ProjectCodeSequence();
            seq.setTenantId(tenant.getId());
            seq.setNextValue(1L);
            sequences.save(seq);
        }
        for (String channel : List.of("in_app", "email", "wecom", "feishu", "dingtalk", "robot")) {
            NotificationChannel row = new NotificationChannel();
            row.setTenantId(tenant.getId());
            row.setChannel(channel);
            row.setEnabled(true);
            row.setDriver("local");
            channels.save(row);
        }
        SystemSetting setting = new SystemSetting();
        setting.setTenantId(tenant.getId());
        setting.setSettingKey("attachment_limits");
        setting.setValue(Jsons.write(Map.of(
                "max_size_mb", 20,
                "max_count", 5,
                "allowed_extensions", List.of("jpg", "jpeg", "png", "gif", "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "zip", "rar", "7z")
        )));
        settings.save(setting);
        StorageType local = storageType(tenant.getId(), "本地目录", "local");
        storageType(tenant.getId(), "对象存储", "s3");
        storageType(tenant.getId(), "FTP", "ftp");
        storageType(tenant.getId(), "SFTP", "sftp");
        storageType(tenant.getId(), "网络共享目录", "shared");
        try {
            Path dir = Path.of("data", "tenants", String.valueOf(tenant.getId()));
            Files.createDirectories(dir);
            StorageConfig config = new StorageConfig();
            config.setTenantId(tenant.getId());
            config.setStorageTypeId(local.getId());
            config.setName("默认本地存储");
            config.setBasePath(dir.toAbsolutePath().toString());
            config.setActive(true);
            config.setStatus("active");
            storageConfigs.save(config);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        flow(tenant.getId(), "默认两级审批", "active", 10, twoLevel());
        flow(tenant.getId(), "不审批", "disabled", 20, zeroLevel());
        return tenant;
    }

    private Department dept(Long tenantId, String name, Department parent) {
        Department dept = new Department();
        dept.setTenantId(tenantId);
        dept.setName(name);
        dept.setParentId(parent == null ? null : parent.getId());
        departments.save(dept);
        dept.setPath((parent == null ? "/" : parent.getPath()) + dept.getId() + "/");
        return departments.save(dept);
    }

    private Role role(Long tenantId, String code, String name, String scope, List<String> permissions, List<String> menus) {
        Role role = new Role();
        role.setTenantId(tenantId);
        role.setCode(code);
        role.setName(name);
        role.setBuiltin(true);
        role.setStatus("active");
        role.setDataScope(scope);
        role.setPermissions(Jsons.write(permissions));
        role.setMenus(Jsons.write(menus));
        return roles.save(role);
    }

    private AppUser user(Long tenantId, String login, String name, String nickname, Long deptId, String phone, String openid) {
        AppUser user = new AppUser();
        user.setTenantId(tenantId);
        user.setLoginName(login);
        user.setName(name);
        user.setNickname(nickname);
        user.setDepartmentId(deptId);
        user.setPhone(phone);
        user.setWechatOpenid(openid);
        user.setPassword(encoder.encode("Admin@123"));
        user.setStatus("active");
        user.setMustChangePassword(false);
        user.setLocked(false);
        user.setFailedLoginCount(0);
        user.setSessionVersion(1);
        return users.save(user);
    }

    private void link(Long tenantId, Long userId, Long roleId) {
        UserRole link = new UserRole();
        link.setTenantId(tenantId);
        link.setUserId(userId);
        link.setRoleId(roleId);
        userRoles.save(link);
    }

    private void bindManager(Long tenantId, Long projectId, Long userId) {
        ProjectManager row = new ProjectManager();
        row.setTenantId(tenantId);
        row.setProjectId(projectId);
        row.setUserId(userId);
        managers.save(row);
    }

    private void bindMember(Long tenantId, Long projectId, Long userId) {
        ProjectMember row = new ProjectMember();
        row.setTenantId(tenantId);
        row.setProjectId(projectId);
        row.setUserId(userId);
        members.save(row);
    }

    private StorageType storageType(Long tenantId, String name, String adapter) {
        StorageType type = new StorageType();
        type.setTenantId(tenantId);
        type.setName(name);
        type.setAdapter(adapter);
        type.setParameterSchema("[]");
        type.setStatus("active");
        type.setExample(true);
        return storageTypes.save(type);
    }

    private void flow(Long tenantId, String name, String status, int priority, String definition) {
        ApprovalFlow flow = new ApprovalFlow();
        flow.setTenantId(tenantId);
        flow.setName(name);
        flow.setScopeType("all");
        flow.setScopeIds("[]");
        flow.setPriority(priority);
        flow.setStatus(status);
        flow.setCurrentVersion(1);
        flows.save(flow);
        ApprovalFlowVersion version = new ApprovalFlowVersion();
        version.setTenantId(tenantId);
        version.setFlowId(flow.getId());
        version.setVersion(1);
        version.setDefinition(definition);
        versions.save(version);
    }

    private String twoLevel() {
        return """
                {"nodes":[
                  {"id":"start","type":"start","name":"提交"},
                  {"id":"pm","type":"approval","name":"项目负责人审批","approver_type":"project_manager","timeout_hours":24},
                  {"id":"dh","type":"approval","name":"部门负责人审批","approver_type":"department_head","timeout_hours":24},
                  {"id":"end","type":"end","name":"结束"}
                ],"edges":[
                  {"from":"start","to":"pm"},{"from":"pm","to":"dh"},{"from":"dh","to":"end"}
                ]}
                """;
    }

    private String zeroLevel() {
        return """
                {"nodes":[{"id":"start","type":"start","name":"提交"},{"id":"end","type":"end","name":"结束"}],
                 "edges":[{"from":"start","to":"end"}]}
                """;
    }
}
