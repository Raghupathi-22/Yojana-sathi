package com.yojanasathi.ai;

import com.yojanasathi.ai.AiDtos.ChatProfile;
import com.yojanasathi.common.Gender;
import com.yojanasathi.common.Occupation;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class ChatServiceTest {
    @Test void shortProfileAndFollowupWorkWithoutPythonOrLlm() {
        ChatProfile p = ChatService.localExtract("32, telangana, software", ChatProfile.empty(), "age");
        assertThat(p.age()).isEqualTo(32);
        assertThat(p.stateCode()).isEqualTo("TS");
        assertThat(p.occupation()).isEqualTo(Occupation.SALARIED);
        assertThat(ChatService.missing(p)).containsExactly("gender","annualIncome");
        p = ChatService.localExtract("Male",p,"gender");
        assertThat(p.gender()).isEqualTo(Gender.MALE);
        p = ChatService.localExtract("1000000",p,"annualIncome");
        assertThat(p.annualIncome()).isEqualTo(1_000_000L);
        assertThat(ChatService.missing(p)).isEmpty();
    }
    @Test void standaloneAgeIsNeverRepeated() {
        ChatProfile p=new ChatProfile(null,null,"TS",null,null,null,null,null);
        p=ChatService.localExtract("32",p,"age");
        assertThat(p.age()).isEqualTo(32);
        assertThat(ChatService.missing(p)).doesNotContain("age");
    }
}
