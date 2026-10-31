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
                                         
                                                                    
        int totalPages = (int) Math.ceil((double) totalElements / pageSize);
        Meta meta = new Meta(page, pageSize, totalElements, totalPages);
        return new ResultPageDTO<>(meta, content);

    }
}
