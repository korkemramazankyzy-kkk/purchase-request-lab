
package com.example.purchase.client;

import com.example.purchase.domain.DownstreamRejected;
import com.example.purchase.domain.DownstreamUnavailable;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class HttpPurchaseOrderGateway implements PurchaseOrderGateway {

    private final RestClient restClient;

    public HttpPurchaseOrderGateway(RestClient downstreamRestClient) {
        this.restClient = downstreamRestClient;
    }

    @Override
    public String submit(String businessKey) {
        try {
            return restClient.post()
                    .uri("/budget/check")
                    .body(new BudgetCheckRequest(businessKey))
                    .retrieve()
                    .onStatus(
                            HttpStatusCode::isError,
                            (request, response) -> {
                                int status = response.getStatusCode().value();

                                if (status == 429 || status >= 500) {
                                    throw new DownstreamUnavailable(
                                            "downstream unavailable"
                                    );
                                }

                                throw new DownstreamRejected(
                                        "downstream rejected the request"
                                );
                            }
                    )
                    .body(String.class);

        } catch (DownstreamUnavailable | DownstreamRejected exception) {
            throw exception;
        } catch (RestClientException exception) {
            throw new DownstreamUnavailable(
                    "downstream unavailable",
                    exception
            );
        }
    }

    private record BudgetCheckRequest(String businessKey) {
    }
}
