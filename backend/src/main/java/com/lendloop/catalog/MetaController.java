package com.lendloop.catalog;

import com.lendloop.common.AppProperties;
import com.lendloop.user.VerificationService;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Reference data and settings the frontend needs before anyone signs in. */
@RestController
public class MetaController {

    public record Meta(College college, List<CategoryDto> categories, List<LocationDto> locations, List<DepartmentDto> departments,
                       boolean demoData, boolean demoInbox, List<DemoAccount> demoAccounts) {
    }

    public record College(String name, String shortName, List<String> emailDomains, String rollNumberHint) {
    }

    public record CategoryDto(Long id, String name, String description, String icon, String color) {
    }

    public record LocationDto(Long id, String name, String zone) {
    }

    public record DepartmentDto(Long id, String code, String name) {
    }

    /** Synthetic accounts that exist only when the demo data is loaded. */
    public record DemoAccount(String label, String login, String password) {
    }

    private final CategoryRepository categories;
    private final CampusLocationRepository locations;
    private final DepartmentRepository departments;
    private final VerificationService verification;
    private final AppProperties props;

    public MetaController(CategoryRepository categories, CampusLocationRepository locations, DepartmentRepository departments,
                          VerificationService verification, AppProperties props) {
        this.categories = categories;
        this.locations = locations;
        this.departments = departments;
        this.verification = verification;
        this.props = props;
    }

    @GetMapping("/api/meta")
    @Transactional(readOnly = true)
    public Meta meta() {
        AppProperties.College c = props.college();
        List<DemoAccount> demo = props.demoMode() ? List.of(
                new DemoAccount("Student (seller)", "aarav.sharma@thapar.test", "Student@123"),
                new DemoAccount("Student (buyer)", "priya.patel@thapar.test", "Student@123"),
                new DemoAccount("Admin", "admin@thapar.test", "Admin@123")) : List.of();
        return new Meta(new College(c.name(), c.shortName(), c.domains(), c.rollNumberHint()),
                categories.findAllByOrderBySortOrder().stream()
                        .map(x -> new CategoryDto(x.getId(), x.getName(), x.getDescription(), x.getIconKey(), x.getColorHex())).toList(),
                locations.findAllByOrderBySortOrder().stream().map(x -> new LocationDto(x.getId(), x.getName(), x.getZone().name())).toList(),
                departments.findByAcademicTrueOrderByName().stream().map(x -> new DepartmentDto(x.getId(), x.getCode(), x.getName())).toList(),
                props.demoMode(), verification.isDemoMode(), demo);
    }
}
