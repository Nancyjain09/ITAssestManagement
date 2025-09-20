package com.lms.demo.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.lms.demo.model.AssetRequest;
import com.lms.demo.model.RequestStatus;
import com.lms.demo.model.User;

import java.util.List;

@Repository
public interface AssetRequestRepository extends JpaRepository<AssetRequest, Long> {

    // Find all requests by a user
    List<AssetRequest> findByRequester(User requester);

    // Find requests by status
    List<AssetRequest> findByStatus(RequestStatus status);

    // Find pending requests of a user
    List<AssetRequest> findByRequesterAndStatus(User requester, RequestStatus status);
}
