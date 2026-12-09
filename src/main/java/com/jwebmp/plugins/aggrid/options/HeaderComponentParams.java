package com.jwebmp.plugins.aggrid.options;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.jwebmp.plugins.aggrid.headers.DefaultInnerHeaderComponent;

/**
 * Represents headerComponentParams for AG Grid headers, allowing template overrides and inner header components.
 *
 * @param <J> the self-referencing generic type
 */
@JsonAutoDetect(
        fieldVisibility = JsonAutoDetect.Visibility.ANY,
        getterVisibility = JsonAutoDetect.Visibility.NONE,
        setterVisibility = JsonAutoDetect.Visibility.NONE)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class HeaderComponentParams<J extends HeaderComponentParams<J>> {
    /**
     * Custom HTML template for the Provided Header Component. Should re-use the same data-ref attributes.
     */
    @JsonProperty("template")
    private String template;

    /**
     * A custom inner header component to render the header text area, retaining grid-managed functionality.
     */
    @JsonProperty("innerHeaderComponent")
    private DefaultInnerHeaderComponent<?> innerHeaderComponent;

    /**
     * Additional parameters passed to the innerHeaderComponent.
     */
    @JsonProperty("innerHeaderComponentParams")
    private Object innerHeaderComponentParams;

    public String getTemplate() {
        return template;
    }

    public @org.jspecify.annotations.NonNull J setTemplate(String template) {
        this.template = template;
        return (J) this;
    }

    public DefaultInnerHeaderComponent<?> getInnerHeaderComponent() {
        return innerHeaderComponent;
    }

    public @org.jspecify.annotations.NonNull J setInnerHeaderComponent(DefaultInnerHeaderComponent<?> innerHeaderComponent) {
        this.innerHeaderComponent = innerHeaderComponent;
        return (J) this;
    }

    public Object getInnerHeaderComponentParams() {
        return innerHeaderComponentParams;
    }

    public @org.jspecify.annotations.NonNull J setInnerHeaderComponentParams(Object innerHeaderComponentParams) {
        this.innerHeaderComponentParams = innerHeaderComponentParams;
        return (J) this;
    }
}
