package vn.staynest.dto;

import java.util.List;

public record ResultPageDTO<T>(
        Meta meta,                        
        List<T> content                             
) {
    public record Meta(
            int page,                               
            int pageSize,                     
            long totalElements,                
            int totalPages                 
    ) {
    }

    public static <T> ResultPageDTO<T> of(
            List<T> content,
            int page,
            int pageSize,
            long totalElements) {
                                         
                                                                    
        if(page<0 || pageSize<1 || totalElements<0)throw new IllegalArgumentException("Invalid pagination metadata");
        int totalPages = Math.toIntExact(totalElements/pageSize+(totalElements%pageSize==0?0:1));
        Meta meta = new Meta(page, pageSize, totalElements, totalPages);
        return new ResultPageDTO<>(meta, content);
    }

    public static <T> ResultPageDTO<T> empty() {
        return new ResultPageDTO<>(new Meta(0, 10, 0, 0), List.of());
    }

    public static <T> ResultPageDTO<T> empty(int page, int pageSize) {
        return new ResultPageDTO<>(new Meta(page, Math.max(pageSize, 1), 0, 0), List.of());
    }
}
