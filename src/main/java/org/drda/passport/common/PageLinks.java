package org.drda.passport.common;

import org.springframework.data.domain.Page;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** Builds the Previous and Next addresses, keeping the search and filters. */
@Component("pageLinks")
public class PageLinks {

    public String before(Page<?> page) {
        return address(page.getNumber() - 1);
    }

    public String after(Page<?> page) {
        return address(page.getNumber() + 1);
    }

    public String range(Page<?> page) {
        long first = page.getPageable().getOffset() + 1;
        return first + " to " + (first + page.getNumberOfElements() - 1) + " of " + page.getTotalElements();
    }

    private static String address(int number) {
        var address = ServletUriComponentsBuilder.fromCurrentRequest()
                .replaceQueryParam("page", number).build();
        return address.getPath() + "?" + address.getQuery();
    }
}
