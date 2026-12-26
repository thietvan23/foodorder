package com.haui.FoodApp.menu.service;

import com.haui.FoodApp.menu.Repository.MenuRepository;
import com.haui.FoodApp.menu.dto.MenuDTO;
import com.haui.FoodApp.menu.dto.RecommendationRequest;
import com.haui.FoodApp.menu.entity.Menu;
import com.haui.FoodApp.response.Response;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.modelmapper.ModelMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class RecommendationServiceImpl implements RecommendationService {
    private static final int MAX_RESULTS = 3;
    private static final int MAX_FREE_FORM_MENUS = 100;
    private static final int MAX_TAG_MENUS = 25;

    private final MenuRepository menuRepository;
    private final MenuAiClient ai;
    private final ModelMapper modelMapper;

    @Override
    public Response<List<MenuDTO>> recommend(RecommendationRequest request) {
        // Không giữ transaction trong lúc chờ dịch vụ AI.
        MenuPreferences preferences = MenuPreferences.parse(request.prompt());
        String reason = null;
        if (request.sharePrompt() && ai.isConfigured()) {
            // AI tự hiểu nguyên câu, nên không lọc trước bằng từ khóa.
            List<Menu> menus = new ArrayList<>(menuRepository.findRecommendations(false, "", MAX_FREE_FORM_MENUS));
            if (preferences.random()) {
                Collections.shuffle(menus);
            }
            Map<Long, Menu> candidates = byId(menus);
            if (candidates.isEmpty()) {
                return response(List.of(), "EMPTY", null);
            }
            var selection = ai.selectByPrompt(request.prompt().strip(), candidates,
                    Math.min(MAX_RESULTS, candidates.size()));
            if (selection.fallbackReason() == null) {
                return aiResponse(selection.ids(), candidates);
            }
            reason = selection.fallbackReason();
        }

        // Luật từ khóa chỉ dùng khi không gửi nguyên câu hoặc AI không trả được kết quả.
        if (preferences.random()) {
            List<Menu> choices = menuRepository.findRandomMenus(preferences.mild(),
                    preferences.randomPattern(), preferences.count());
            return response(choices, choices.isEmpty() ? "EMPTY" : "RANDOM", reason);
        }
        if (!ai.isConfigured()) {
            reason = "MISSING_KEY";
        } else if (!request.sharePrompt()) {
            if (preferences.tags().isEmpty()) {
                reason = "NO_TAGS";
            } else {
                Map<Long, Menu> candidates = byId(menuRepository.findRecommendations(
                        preferences.mild(), preferences.preferredPattern(), MAX_TAG_MENUS));
                if (candidates.isEmpty()) {
                    return response(List.of(), "EMPTY", null);
                }
                var selection = ai.selectByTags(preferences.tags(), candidates,
                        Math.min(preferences.count(), candidates.size()));
                if (selection.fallbackReason() == null) {
                    return aiResponse(selection.ids(), candidates);
                }
                reason = selection.fallbackReason();
            }
        }

        List<Menu> popular = menuRepository.findRecommendations(preferences.mild(), "", preferences.count());
        return response(popular, popular.isEmpty() ? "EMPTY" : "BEST_SELLERS", reason);
    }

    private Map<Long, Menu> byId(List<Menu> menus) {
        Map<Long, Menu> result = new LinkedHashMap<>();
        for (Menu menu : menus) {
            result.put(menu.getId(), menu);
        }
        return result;
    }

    private Response<List<MenuDTO>> aiResponse(List<Long> ids, Map<Long, Menu> candidates) {
        List<Menu> selected = ids.stream().map(candidates::get).toList();
        return response(selected, selected.isEmpty() ? "EMPTY" : "AI", null);
    }

    private Response<List<MenuDTO>> response(List<Menu> menus, String source, String reason) {
        List<MenuDTO> data = new ArrayList<>();
        for (Menu menu : menus) {
            MenuDTO dto = modelMapper.map(menu, MenuDTO.class);
            dto.setCategoryId(menu.getCategory().getId());
            data.add(dto);
        }
        return Response.<List<MenuDTO>>builder()
                .statusCode(HttpStatus.OK.value())
                .message(data.isEmpty() ? "Không có món phù hợp" : "Lấy gợi ý thành công")
                .data(data)
                .meta(reason == null ? Map.of("source", source) : Map.of("source", source, "reason", reason))
                .build();
    }
}
