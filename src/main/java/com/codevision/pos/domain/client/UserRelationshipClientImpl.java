package com.codevision.pos.domain.client;

import com.codevision.pos.web.dto.generic.ResponseGenericDTO;
import com.codevision.pos.web.dto.userRelationship.UserRelationshipDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserRelationshipClientImpl implements IUserRelationship {

    private final IUserRelationshipClient iUserRelationshipClient;

    @Override
    public ResponseGenericDTO createUserRelationship(UserRelationshipDTO userRelationshipDTO) {
        ResponseEntity<ResponseGenericDTO> response =
                this.iUserRelationshipClient.createUserRelationship(userRelationshipDTO);
        return response.getStatusCode().is2xxSuccessful() ? response.getBody() : null;
    }
}