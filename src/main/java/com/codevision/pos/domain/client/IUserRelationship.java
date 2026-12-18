package com.codevision.pos.domain.client;

import com.codevision.pos.web.dto.generic.ResponseGenericDTO;
import com.codevision.pos.web.dto.userRelationship.UserRelationshipDTO;

public interface IUserRelationship {

    ResponseGenericDTO createUserRelationship(UserRelationshipDTO userRelationshipDTO);
}