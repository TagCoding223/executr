package com.executr.controller;

import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.executr.dto.request.ProposalRequestDto;
import com.executr.dto.request.RejectRequest;
import com.executr.entity.ProblemProposal;
import com.executr.entity.ProblemProposal.ProposalStatus;
import com.executr.repository.projection.ProposalSummaryProjection;
import com.executr.service.AdminService;
import com.executr.service.ProblemProposalService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService adminService;
    private final ProblemProposalService problemProposalService;

    @GetMapping("/stats")
    public ResponseEntity<?> getStats() {
        return ResponseEntity.ok(adminService.getDashboardStats());
    }

    @GetMapping("/proposals")
    public ResponseEntity<Page<ProposalSummaryProjection>> getProposals(
            @RequestParam(defaultValue = "PENDING") ProposalStatus status,
            @RequestParam(defaultValue = "") String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(adminService.getProposalsByStatus(status, search, page, size));
    }

    @PostMapping("/proposals/{id}/approve")
    public ResponseEntity<?> approveProposal(
            @PathVariable Long id,
            @RequestBody(required = false) ProposalRequestDto requestDto) {
        adminService.approveOrSyncProposal(id, requestDto);
        return ResponseEntity.ok(Map.of("message", "Problem approved/synced with live problems successfully."));
    }

    @PostMapping("/proposals/{id}/reject")
    public ResponseEntity<?> rejectProposal(
            @PathVariable Long id,
            @RequestParam(defaultValue = "false") boolean removeLiveProblem,
            @RequestBody(required = false) RejectRequest request) {
        String feedback = request != null ? request.getFeedback() : null;
        adminService.rejectProposal(id, feedback, removeLiveProblem);
        return ResponseEntity.ok(Map.of("message", "Problem proposal rejected."));
    }

    @PutMapping("/proposals/{id}")
    public ResponseEntity<?> updateProposal(
            @PathVariable Long id,
            @RequestBody ProposalRequestDto requestDto) {
        problemProposalService.updateProposal(id, requestDto);
        return ResponseEntity.ok(Map.of("message", "Proposal updated successfully."));
    }

    @GetMapping("/proposals/{id}")
    public ResponseEntity<ProblemProposal> getProposalById(@PathVariable Long id) {
        return ResponseEntity.ok(adminService.getProposalById(id));
    }

    @DeleteMapping("/proposals/{id}")
    public ResponseEntity<?> deleteProposal(
            @PathVariable Long id,
            @RequestParam(defaultValue = "both") String target) {
        adminService.deleteProposal(id, target);
        return ResponseEntity.ok(Map.of("message", "Deleted successfully (" + target + ")."));
    }

    @PostMapping("/proposals/{id}/move-to-pending")
    public ResponseEntity<?> moveToPending(@PathVariable Long id) {
        adminService.moveToPending(id);
        return ResponseEntity.ok(Map.of("message", "Proposal moved back to pending."));
    }
}