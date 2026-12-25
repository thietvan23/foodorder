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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class RecommendationServiceImpl implements RecommendationService {
    private static final int RESULT_LIMIT = 3;
    private final MenuRepository menuRepository;
    private final MenuAiClient ai;
    private final ModelMapper modelMapper;

    @Override
    public Response<List<MenuDTO>> recommend(RecommendationRequest request) {
        // Không giữ transaction trong lúc chờ dịch vụ AI.
        MenuPreferences preferences = MenuPreferences.parse(request.prompt());
        String reason;
        if (!ai.isConfigured()) {
            reason = "MISSING_KEY";
        } else if (preferences.tags().isEmpty()) {
            reason = "NO_TAGS";
        } else {
            Map<Long, Menu> candidates = new LinkedHashMap<>();
            for (Menu menu : menuRepository.findRecommendations(preferences.mild(), preferences.preferredPattern(), 25)) {
                candidates.put(menu.getId(), menu);
            }
            if (candidates.isEmpty()) {
                return response(List.of(), "EMPTY", null);
            }
            var selection = ai.select(preferences, candidates, Math.min(RESULT_LIMIT, candidates.size()));
            if (!selection.ids().isEmpty()) {
                List<Menu> selected = new ArrayList<>();
                for (Long id : selection.ids()) {
                    selected.add(candidates.get(id));
                }
                return response(selected, "AI", null);
            }
            reason = selection.fallbackReason();
        }

        List<Menu> popular = menuRepository.findRecommendations(preferences.mild(), "", RESULT_LIMIT);
        return response(popular, popular.isEmpty() ? "EMPTY" : "BEST_SELLERS", reason);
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
