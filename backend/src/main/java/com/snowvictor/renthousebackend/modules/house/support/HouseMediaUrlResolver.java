package com.snowvictor.renthousebackend.modules.house.support;

import cn.hutool.core.util.StrUtil;
import com.snowvictor.renthousebackend.common.utils.FileUrlBuilder;
import com.snowvictor.renthousebackend.modules.house.entity.HouseImage;
import com.snowvictor.renthousebackend.modules.system.entity.FileDetail;
import com.snowvictor.renthousebackend.modules.system.service.FileDetailService;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Component
public class HouseMediaUrlResolver {

    private final FileDetailService fileDetailService;
    private final FileUrlBuilder fileUrlBuilder;

    public HouseMediaUrlResolver(FileDetailService fileDetailService, FileUrlBuilder fileUrlBuilder) {
        this.fileDetailService = fileDetailService;
        this.fileUrlBuilder = fileUrlBuilder;
    }

    public PreparedHouseMedia prepareForStorage(List<String> rawImageUrls, List<String> rawImageIds, String rawCoverUrl) {
        List<PreparedMediaItem> preparedItems = new ArrayList<>();

        if (rawImageUrls != null) {
            for (int i = 0; i < rawImageUrls.size() && preparedItems.size() < 20; i++) {
                String rawUrl = StrUtil.trim(rawImageUrls.get(i));
                if (StrUtil.isBlank(rawUrl)) {
                    continue;
                }

                String fileId = rawImageIds != null && i < rawImageIds.size()
                        ? StrUtil.trimToNull(rawImageIds.get(i))
                        : null;
                String normalizedUrl = normalizeUrlForStorage(rawUrl, fileId);

                boolean duplicated = preparedItems.stream()
                        .anyMatch(item -> Objects.equals(item.normalizedUrl(), normalizedUrl));
                if (duplicated) {
                    continue;
                }

                preparedItems.add(new PreparedMediaItem(rawUrl, normalizedUrl, fileId));
            }
        }

        String normalizedCoverUrl = normalizeCoverUrlForStorage(rawCoverUrl, preparedItems);
        if (StrUtil.isBlank(normalizedCoverUrl) && !preparedItems.isEmpty()) {
            normalizedCoverUrl = preparedItems.getFirst().normalizedUrl();
        }

        return new PreparedHouseMedia(
                preparedItems.stream().map(PreparedMediaItem::normalizedUrl).toList(),
                preparedItems.stream().map(PreparedMediaItem::fileId).toList(),
                normalizedCoverUrl
        );
    }

    public ResolvedHouseMedia resolveForDisplay(List<HouseImage> houseImages, String rawCoverUrl) {
        List<ResolvedMediaItem> resolvedItems = new ArrayList<>();

        if (houseImages != null) {
            for (HouseImage houseImage : houseImages) {
                if (houseImage == null || StrUtil.isBlank(houseImage.getImgUrl())) {
                    continue;
                }

                String rawUrl = StrUtil.trim(houseImage.getImgUrl());
                String fileId = StrUtil.trimToNull(houseImage.getFileId());
                String resolvedUrl = resolveDisplayUrl(rawUrl, fileId);
                resolvedItems.add(new ResolvedMediaItem(rawUrl, resolvedUrl, fileId));
            }
        }

        String resolvedCoverUrl = resolveCoverUrlForDisplay(rawCoverUrl, resolvedItems);

        return new ResolvedHouseMedia(
                resolvedItems.stream().map(ResolvedMediaItem::resolvedUrl).toList(),
                resolvedItems.stream().map(ResolvedMediaItem::fileId).toList(),
                resolvedCoverUrl
        );
    }

    public String normalizeUrlForStorage(String rawUrl, String fileId) {
        String trimmedUrl = StrUtil.trim(rawUrl);
        if (StrUtil.isBlank(trimmedUrl)) {
            return trimmedUrl;
        }

        FileDetail fileDetail = getFileDetail(fileId, trimmedUrl);
        if (fileDetail != null && StrUtil.isNotBlank(fileDetail.getUrl())) {
            return fileDetail.getUrl();
        }

        return fileUrlBuilder.extractRelativePath(trimmedUrl);
    }

    private String resolveDisplayUrl(String rawUrl, String fileId) {
        FileDetail fileDetail = getFileDetail(fileId, rawUrl);
        if (fileDetail != null && StrUtil.isNotBlank(fileDetail.getUrl())) {
            return fileUrlBuilder.buildFullUrl(fileDetail.getUrl(), fileDetail.getPlatform());
        }

        if (StrUtil.isBlank(rawUrl)) {
            return rawUrl;
        }

        if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) {
            return rawUrl;
        }

        return fileUrlBuilder.buildFullUrl(rawUrl);
    }

    private String normalizeCoverUrlForStorage(String rawCoverUrl, List<PreparedMediaItem> preparedItems) {
        String trimmedCoverUrl = StrUtil.trim(rawCoverUrl);
        if (StrUtil.isBlank(trimmedCoverUrl)) {
            return trimmedCoverUrl;
        }

        for (PreparedMediaItem item : preparedItems) {
            if (Objects.equals(trimmedCoverUrl, item.rawUrl()) || Objects.equals(trimmedCoverUrl, item.normalizedUrl())) {
                return item.normalizedUrl();
            }
        }

        return normalizeUrlForStorage(trimmedCoverUrl, null);
    }

    private String resolveCoverUrlForDisplay(String rawCoverUrl, List<ResolvedMediaItem> resolvedItems) {
        String trimmedCoverUrl = StrUtil.trim(rawCoverUrl);
        if (StrUtil.isBlank(trimmedCoverUrl)) {
            return trimmedCoverUrl;
        }

        for (ResolvedMediaItem item : resolvedItems) {
            if (Objects.equals(trimmedCoverUrl, item.rawUrl()) || Objects.equals(trimmedCoverUrl, item.resolvedUrl())) {
                return item.resolvedUrl();
            }
        }

        return resolveDisplayUrl(trimmedCoverUrl, null);
    }

    private FileDetail getFileDetail(String fileId, String rawUrl) {
        if (StrUtil.isNotBlank(fileId)) {
            FileDetail byId = fileDetailService.getById(fileId);
            if (byId != null) {
                return byId;
            }
        }

        if (StrUtil.isBlank(rawUrl)) {
            return null;
        }

        return fileDetailService.getFileDetailByUrl(rawUrl);
    }

    public record PreparedHouseMedia(List<String> imageUrls, List<String> imageIds, String coverUrl) {
    }

    public record ResolvedHouseMedia(List<String> images, List<String> imageIds, String coverUrl) {
    }

    private record PreparedMediaItem(String rawUrl, String normalizedUrl, String fileId) {
    }

    private record ResolvedMediaItem(String rawUrl, String resolvedUrl, String fileId) {
    }
}
