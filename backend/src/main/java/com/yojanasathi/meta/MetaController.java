package com.yojanasathi.meta;

import com.yojanasathi.common.AreaType;
import com.yojanasathi.common.BenefitType;
import com.yojanasathi.common.Category;
import com.yojanasathi.common.Gender;
import com.yojanasathi.common.Occupation;
import com.yojanasathi.common.SchemeLevel;
import com.yojanasathi.common.SocialCategory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Lists of values used by the web and Android forms, so they never drift from the backend. */
@RestController
public class MetaController {

    public record State(String code, String name) {
    }

    public static final List<State> STATES = List.of(
            new State("AN", "Andaman and Nicobar Islands"), new State("AP", "Andhra Pradesh"),
            new State("AR", "Arunachal Pradesh"), new State("AS", "Assam"), new State("BR", "Bihar"),
            new State("CH", "Chandigarh"), new State("CG", "Chhattisgarh"),
            new State("DN", "Dadra and Nagar Haveli and Daman and Diu"), new State("DL", "Delhi"),
            new State("GA", "Goa"), new State("GJ", "Gujarat"), new State("HR", "Haryana"),
            new State("HP", "Himachal Pradesh"), new State("JK", "Jammu and Kashmir"), new State("JH", "Jharkhand"),
            new State("KA", "Karnataka"), new State("KL", "Kerala"), new State("LA", "Ladakh"),
            new State("LD", "Lakshadweep"), new State("MP", "Madhya Pradesh"), new State("MH", "Maharashtra"),
            new State("MN", "Manipur"), new State("ML", "Meghalaya"), new State("MZ", "Mizoram"),
            new State("NL", "Nagaland"), new State("OD", "Odisha"), new State("PY", "Puducherry"),
            new State("PB", "Punjab"), new State("RJ", "Rajasthan"), new State("SK", "Sikkim"),
            new State("TN", "Tamil Nadu"), new State("TS", "Telangana"), new State("TR", "Tripura"),
            new State("UP", "Uttar Pradesh"), new State("UK", "Uttarakhand"), new State("WB", "West Bengal"));

    @GetMapping("/api/meta")
    public Map<String, Object> meta() {
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("states", STATES);
        meta.put("genders", names(Gender.values()));
        meta.put("occupations", names(Occupation.values()));
        meta.put("socialCategories", names(SocialCategory.values()));
        meta.put("areaTypes", names(AreaType.values()));
        meta.put("categories", names(Category.values()));
        meta.put("benefitTypes", names(BenefitType.values()));
        meta.put("levels", names(SchemeLevel.values()));
        return meta;
    }

    private static List<String> names(Enum<?>[] values) {
        return Arrays.stream(values).map(Enum::name).toList();
    }
}
