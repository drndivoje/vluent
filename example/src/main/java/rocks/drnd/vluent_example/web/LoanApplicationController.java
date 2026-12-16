package rocks.drnd.vluent_example.web;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import rocks.drnd.vluent_example.dto.ApprovalRequest;
import rocks.drnd.vluent_example.dto.LoanApplicationRequest;
import rocks.drnd.vluent_example.dto.LoanApplicationResponse;
import rocks.drnd.vluent_example.service.LoanApplicationService;

@RestController
public class LoanApplicationController {

  private final LoanApplicationService loanApplicationService;

  public LoanApplicationController(LoanApplicationService loanApplicationService) {
    this.loanApplicationService = loanApplicationService;
  }

  // Runs LoanApplicationValidator and LoanLimitsValidator
  @PostMapping("/users/{id}/loan-applications")
  public ResponseEntity<LoanApplicationResponse> submit(
      @PathVariable String id, @RequestBody @Valid LoanApplicationRequest request) {
    return loanApplicationService
        .submit(id, request)
        .map(created -> new ResponseEntity<>(created, HttpStatus.CREATED))
        .orElseGet(() -> ResponseEntity.notFound().build());
  }

  @GetMapping("/loan-applications/{id}")
  public ResponseEntity<LoanApplicationResponse> get(@PathVariable String id) {
    return ResponseEntity.of(loanApplicationService.findById(id));
  }

  // No @Valid: the amount is checked when the changed entity is saved
  @PostMapping("/loan-applications/{id}/approval")
  public ResponseEntity<LoanApplicationResponse> approve(
      @PathVariable String id, @RequestBody ApprovalRequest request) {
    return ResponseEntity.of(loanApplicationService.approve(id, request.approvedAmount()));
  }
}
