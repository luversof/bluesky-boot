package io.github.luversof.boot.web.servlet.support;

import java.util.Map.Entry;

import io.github.luversof.boot.web.DomainModuleProperties;
import io.github.luversof.boot.web.DomainProperties;
import jakarta.servlet.http.HttpServletRequest;

/** A resolver that resolves moduleName based on a combination of Domain and AddPathPattern. */
public class DomainAddPathPatternModuleNameResolver extends AbstractModuleNameResolver {

  public DomainAddPathPatternModuleNameResolver(DomainModuleProperties domainModuleProperties) {
    super(domainModuleProperties);
  }

  @Override
  protected Entry<String, DomainProperties> getModulePropertiesEntry(
      HttpServletRequest request, DomainModuleProperties domainModuleProperties) {
    // 도메인으로 먼저 거르고, 2개 이상 남으면 addPathPattern 으로 하나를 고른다
    var moduleEntryList =
        domainModuleProperties.getModules().entrySet().stream()
            .filter(moduleEntry ->
                DomainModuleNameResolver.checkDomain(request, moduleEntry.getValue()))
            .toList();

    if (moduleEntryList.size() > 1) {
      return AddPathPatternModuleNameResolver.longestMatch(
          moduleEntryList, request.getServletPath());
    }
    return moduleEntryList.size() == 1 ? moduleEntryList.get(0) : null;
  }
}
